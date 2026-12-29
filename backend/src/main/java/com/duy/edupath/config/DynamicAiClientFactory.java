package com.duy.edupath.config;

import com.duy.edupath.auth.AiProvider;
import com.duy.edupath.auth.User;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DynamicAiClientFactory {

    private final String ollamaBaseUrl;
    private final String visionModel;
    private final SecretEncryptionService encryptionService;

    public DynamicAiClientFactory(
            @Value("${spring.ai.ollama.base-url}") String ollamaBaseUrl,
            @Value("${app.ai.vision-model:qwen2.5vl:7b}") String visionModel,
            SecretEncryptionService encryptionService) {
        this.ollamaBaseUrl = ollamaBaseUrl;
        this.visionModel = visionModel;
        this.encryptionService = encryptionService;
    }

    public ChatModel forUser(User user) {
        AiProvider provider = AiProvider.valueOf(user.getPreferredAiProvider());
        return switch (provider) {
            case OLLAMA -> ollamaModel(user.getOllamaModel());
            case OPENAI_COMPATIBLE -> createCloudModel(user);
        };
    }

    public ChatModel forVision(User user) {
        return switch (AiProvider.valueOf(user.getPreferredAiProvider())) {
            case OLLAMA -> ollamaModel(visionModel);
            case OPENAI_COMPATIBLE -> createCloudModel(user);
        };
    }

    private ChatModel ollamaModel(String model) {
        return OllamaChatModel.builder()
                .ollamaApi(OllamaApi.builder().baseUrl(ollamaBaseUrl).build())
                .defaultOptions(OllamaOptions.builder().model(model).build())
                .build();
    }

    private ChatModel createCloudModel(User user) {
        if (user.getCloudBaseUrl() == null || user.getCloudModel() == null || user.getCloudApiKey() == null) {
            throw new IllegalStateException("Cloud AI settings are incomplete for this user.");
        }
        String apiKey = encryptionService.decrypt(user.getCloudApiKey());
        String baseUrl = user.getCloudBaseUrl().replaceAll("/+$", "");
        String path = java.net.URI.create(baseUrl).getPath();
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(baseUrl)
                .completionsPath(path == null || path.isEmpty() ? "/v1/chat/completions" : "/chat/completions")
                .apiKey(apiKey)
                .build();
        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(user.getCloudModel()).build())
                .build();
    }
}
