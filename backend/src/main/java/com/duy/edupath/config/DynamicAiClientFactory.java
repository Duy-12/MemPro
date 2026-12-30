package com.duy.edupath.config;

import com.duy.edupath.auth.AiProvider;
import com.duy.edupath.auth.User;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.codec.json.Jackson2JsonDecoder;
import org.springframework.http.codec.json.Jackson2JsonEncoder;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class DynamicAiClientFactory {

    private final String ollamaBaseUrl;
    private final String defaultStudyModel;
    private final String defaultVisionModel;
    private final AiProvider defaultIngestionProvider;
    private final String defaultIngestionBaseUrl;
    private final String defaultIngestionApiKey;
    private final String defaultIngestionModel;
    private final boolean allowLocalCloudEndpoints;
    private final SecretEncryptionService encryptionService;

    @Autowired
    public DynamicAiClientFactory(
            @Value("${spring.ai.ollama.base-url}") String ollamaBaseUrl,
            @Value("${app.ai.study-model:${OLLAMA_DEFAULT_MODEL:qwen3:8b}}") String defaultStudyModel,
            @Value("${app.ai.vision-model:qwen2.5vl:7b}") String defaultVisionModel,
            @Value("${app.ai.cloud.base-url:${CLOUD_AI_BASE_URL:https://generativelanguage.googleapis.com/v1beta/openai}}") String defaultCloudBaseUrl,
            @Value("${app.ai.cloud.api-key:${CLOUD_AI_API_KEY:}}") String defaultCloudApiKey,
            @Value("${app.ai.cloud.model:${CLOUD_AI_MODEL:gemini-2.5-flash}}") String defaultCloudModel,
            @Value("${app.ai.ingestion.provider:OPENAI_COMPATIBLE}") String defaultIngestionProvider,
            @Value("${app.ai.ingestion.base-url:}") String defaultIngestionBaseUrl,
            @Value("${app.ai.ingestion.api-key:}") String defaultIngestionApiKey,
            @Value("${app.ai.ingestion.model:}") String defaultIngestionModel,
            @Value("${app.ai.allow-local-cloud-endpoints:false}") boolean allowLocalCloudEndpoints,
            SecretEncryptionService encryptionService) {
        this.ollamaBaseUrl = ollamaBaseUrl;
        this.defaultStudyModel = defaultStudyModel;
        this.defaultVisionModel = defaultVisionModel;
        this.defaultIngestionProvider = AiProvider.valueOf(defaultIngestionProvider.trim().toUpperCase(Locale.ROOT));
        this.defaultIngestionBaseUrl = firstNonBlank(defaultIngestionBaseUrl, defaultCloudBaseUrl);
        this.defaultIngestionApiKey = firstNonBlank(defaultIngestionApiKey, defaultCloudApiKey);
        this.defaultIngestionModel = firstNonBlank(defaultIngestionModel, defaultCloudModel);
        this.allowLocalCloudEndpoints = allowLocalCloudEndpoints;
        this.encryptionService = encryptionService;
    }

    public ChatModel getStudyClient(User user) {
        AiProvider provider = AiProvider.valueOf(user.getPreferredAiProvider());
        return switch (provider) {
            case OLLAMA -> ollamaModel(firstNonBlank(user.getOllamaModel(), defaultStudyModel));
            case OPENAI_COMPATIBLE -> createStudyCloudModel(user);
        };
    }

    public ChatModel getIngestionClient(User user) {
        AiProvider provider = resolveIngestionProvider(user);
        return switch (provider) {
            case OLLAMA -> ollamaModel(firstNonBlank(user.getOllamaModel(), defaultStudyModel));
            case OPENAI_COMPATIBLE -> createIngestionCloudModel(user);
        };
    }

    public ChatModel getVisionClient(User user) {
        AiProvider provider = resolveIngestionProvider(user);
        return switch (provider) {
            case OLLAMA -> ollamaModel(firstNonBlank(user.getIngestionVisionModel(), defaultVisionModel));
            case OPENAI_COMPATIBLE -> createIngestionCloudModel(user);
        };
    }

    public ChatModel forUser(User user) {
        return getStudyClient(user);
    }

    public ChatModel forVision(User user) {
        return getVisionClient(user);
    }

    private AiProvider resolveIngestionProvider(User user) {
        String configured = trimToNull(user.getIngestionAiProvider());
        return configured == null ? defaultIngestionProvider : AiProvider.valueOf(configured);
    }

    private ChatModel ollamaModel(String model) {
        return OllamaChatModel.builder()
                .ollamaApi(OllamaApi.builder().baseUrl(ollamaBaseUrl).build())
                .defaultOptions(OllamaOptions.builder().model(model).build())
                .build();
    }

    private ChatModel createStudyCloudModel(User user) {
        if (user.getCloudBaseUrl() == null || user.getCloudModel() == null || user.getCloudApiKey() == null) {
            throw new IllegalStateException("Cloud AI settings are incomplete for this user.");
        }
        String apiKey = encryptionService.decrypt(user.getCloudApiKey());
        return buildOpenAiCompatibleModel(user.getCloudBaseUrl(), user.getCloudModel(), apiKey);
    }

    private ChatModel createIngestionCloudModel(User user) {
        boolean hasUserIngestionOverride = trimToNull(user.getIngestionAiBaseUrl()) != null
                || trimToNull(user.getIngestionAiApiKey()) != null;
        boolean hasLegacyCloudConfig = trimToNull(user.getCloudBaseUrl()) != null
                && trimToNull(user.getCloudApiKey()) != null;

        String baseUrl;
        String model;
        String apiKey;
        if (hasUserIngestionOverride) {
            baseUrl = firstNonBlank(user.getIngestionAiBaseUrl(), defaultIngestionBaseUrl);
            model = firstNonBlank(user.getIngestionAiModel(), defaultIngestionModel);
            if (trimToNull(user.getIngestionAiApiKey()) != null) {
                apiKey = encryptionService.decrypt(user.getIngestionAiApiKey());
            } else if (isServerDefaultBaseUrl(baseUrl)) {
                // The server API key may only ever be sent to the server's own
                // default endpoint, never to a user-supplied base URL.
                apiKey = defaultIngestionApiKey;
            } else {
                throw new IllegalStateException(
                        "Ingestion AI base URL is overridden but no ingestion API key is configured. "
                                + "Set your own ingestion API key for a custom base URL, "
                                + "or clear the base URL to use the server default endpoint.");
            }
        } else if (defaultIngestionApiKey == null && hasLegacyCloudConfig) {
            baseUrl = user.getCloudBaseUrl();
            model = firstNonBlank(user.getIngestionAiModel(), user.getCloudModel(), defaultIngestionModel);
            apiKey = encryptionService.decrypt(user.getCloudApiKey());
        } else {
            baseUrl = defaultIngestionBaseUrl;
            model = firstNonBlank(user.getIngestionAiModel(), defaultIngestionModel);
            apiKey = defaultIngestionApiKey;
        }

        if (baseUrl == null || model == null || apiKey == null) {
            throw new IllegalStateException(
                    "Ingestion Cloud AI settings are incomplete. Configure an API key or switch ingestion provider to OLLAMA.");
        }
        return buildOpenAiCompatibleModel(baseUrl, model, apiKey);
    }

    private ChatModel buildOpenAiCompatibleModel(String rawBaseUrl, String model, String apiKey) {
        String baseUrl = rawBaseUrl.trim().replaceAll("/+$", "");
        URI validatedUri = CloudUrlValidator.validate(baseUrl, allowLocalCloudEndpoints);
        String path = validatedUri.getPath();
        ObjectMapper lenientMapper = lenientOpenAiObjectMapper();
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(baseUrl)
                .completionsPath(path == null || path.isEmpty() ? "/v1/chat/completions" : "/chat/completions")
                .apiKey(apiKey)
                .restClientBuilder(RestClient.builder()
                        .messageConverters(converters -> converters.forEach(converter -> {
                            if (converter instanceof MappingJackson2HttpMessageConverter jacksonConverter) {
                                jacksonConverter.setObjectMapper(lenientMapper);
                            }
                        })))
                .webClientBuilder(WebClient.builder()
                        .codecs(codecs -> {
                            codecs.defaultCodecs().jackson2JsonDecoder(new Jackson2JsonDecoder(lenientMapper));
                            codecs.defaultCodecs().jackson2JsonEncoder(new Jackson2JsonEncoder(lenientMapper));
                        }))
                .build();
        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(model).build())
                .build();
    }

    /**
     * OpenAI-compatible providers (notably Gemini) return finish_reason values outside
     * Spring AI's enum, e.g. "content_filter: RECITATION" when its recitation filter blocks
     * OCR of a book page. Map such values onto the closest enum constant (or null) instead
     * of failing the whole response deserialization.
     */
    static ObjectMapper lenientOpenAiObjectMapper() {
        ObjectMapper mapper = Jackson2ObjectMapperBuilder.json().build();
        mapper.configure(DeserializationFeature.READ_UNKNOWN_ENUM_VALUES_AS_NULL, true);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        SimpleModule module = new SimpleModule();
        module.addDeserializer(OpenAiApi.ChatCompletionFinishReason.class,
                new JsonDeserializer<>() {
                    @Override
                    public OpenAiApi.ChatCompletionFinishReason deserialize(
                            JsonParser parser, DeserializationContext context) throws IOException {
                        String raw = parser.getValueAsString();
                        if (raw == null || raw.isBlank()) {
                            return null;
                        }
                        String normalized = raw.trim().toLowerCase(Locale.ROOT);
                        int separator = normalized.indexOf(':');
                        if (separator >= 0) {
                            normalized = normalized.substring(0, separator).trim();
                        }
                        return switch (normalized) {
                            case "stop" -> OpenAiApi.ChatCompletionFinishReason.STOP;
                            case "length", "max_tokens" -> OpenAiApi.ChatCompletionFinishReason.LENGTH;
                            case "content_filter", "recitation", "safety" ->
                                    OpenAiApi.ChatCompletionFinishReason.CONTENT_FILTER;
                            case "tool_calls" -> OpenAiApi.ChatCompletionFinishReason.TOOL_CALLS;
                            case "tool_call", "function_call" -> OpenAiApi.ChatCompletionFinishReason.TOOL_CALL;
                            default -> null;
                        };
                    }
                });
        mapper.registerModule(module);
        return mapper;
    }

    private boolean isServerDefaultBaseUrl(String baseUrl) {
        return baseUrl != null
                && defaultIngestionBaseUrl != null
                && normalizeBaseUrl(baseUrl).equals(normalizeBaseUrl(defaultIngestionBaseUrl));
    }

    private String normalizeBaseUrl(String baseUrl) {
        return baseUrl.trim().replaceAll("/+$", "").toLowerCase(Locale.ROOT);
    }

    private String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            String trimmed = trimToNull(candidate);
            if (trimmed != null) {
                return trimmed;
            }
        }
        return null;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
