package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.duy.edupath.auth.User;
import org.junit.jupiter.api.Test;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.openai.OpenAiChatModel;

class DynamicAiClientFactoryTest {

    private final SecretEncryptionService encryptionService =
            new SecretEncryptionService("unit-test-encryption-key-with-at-least-32-bytes");
    private final DynamicAiClientFactory factory =
            new DynamicAiClientFactory("http://localhost:11434", encryptionService);

    @Test
    void buildsOllamaClientUsingPerUserModel() {
        User user = new User("student@example.com", "hash", "Student");
        user.setOllamaModel("qwen3:8b");

        var chatModel = factory.forUser(user);

        assertThat(chatModel).isInstanceOf(OllamaChatModel.class);
        assertThat(chatModel.getDefaultOptions().getModel()).isEqualTo("qwen3:8b");
    }

    @Test
    void buildsOpenAiCompatibleClientFromEncryptedUserSettings() {
        User user = new User("student@example.com", "hash", "Student");
        user.setPreferredAiProvider("OPENAI_COMPATIBLE");
        user.setCloudBaseUrl("https://api.example.com/v1");
        user.setCloudModel("model-x");
        user.setCloudApiKey(encryptionService.encrypt("secret-token"));

        var chatModel = factory.forUser(user);

        assertThat(chatModel).isInstanceOf(OpenAiChatModel.class);
        assertThat(chatModel.getDefaultOptions().getModel()).isEqualTo("model-x");
    }
}
