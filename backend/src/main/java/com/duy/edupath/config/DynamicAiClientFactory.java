package com.duy.edupath.config;

import com.duy.edupath.auth.AiProvider;
import com.duy.edupath.auth.User;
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
import org.springframework.stereotype.Component;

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
            apiKey = trimToNull(user.getIngestionAiApiKey()) != null
                    ? encryptionService.decrypt(user.getIngestionAiApiKey())
                    : defaultIngestionApiKey;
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
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(baseUrl)
                .completionsPath(path == null || path.isEmpty() ? "/v1/chat/completions" : "/chat/completions")
                .apiKey(apiKey)
                .build();
        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(model).build())
                .build();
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
