package com.duy.edupath.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.duy.edupath.config.SecretEncryptionService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.web.server.ResponseStatusException;

class AiSettingsServiceTest {

    private final UserRepository userRepository = Mockito.mock(UserRepository.class);
    private final SecretEncryptionService encryptionService =
            new SecretEncryptionService("unit-test-encryption-key-with-at-least-32-bytes");
    private final AiSettingsService service = new AiSettingsService(userRepository, encryptionService, false);

    @Test
    void cloudApiKeyIsEncryptedAtRestAndNeverReturnedBySettingsApi() {
        User user = new User("student@example.com", "hash", "Student");
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));

        AiSettingsResponse response = service.update("student@example.com", new AiSettingsUpdateRequest(
                AiProvider.OPENAI_COMPATIBLE,
                "qwen3:8b",
                "https://api.example.com/v1",
                "secret-token",
                "model-x",
                false,
                AiProvider.OPENAI_COMPATIBLE,
                "https://generativelanguage.googleapis.com/v1beta/openai",
                "ingestion-secret-token",
                "gemini-2.5-flash",
                "qwen2.5vl:7b",
                false));

        assertThat(user.getCloudApiKey()).isNotEqualTo("secret-token");
        assertThat(encryptionService.decrypt(user.getCloudApiKey())).isEqualTo("secret-token");
        assertThat(user.getIngestionAiApiKey()).isNotEqualTo("ingestion-secret-token");
        assertThat(encryptionService.decrypt(user.getIngestionAiApiKey())).isEqualTo("ingestion-secret-token");
        assertThat(response.hasCloudApiKey()).isTrue();
        assertThat(response.hasIngestionAiApiKey()).isTrue();
        assertThat(response.ingestionAiProvider()).isEqualTo(AiProvider.OPENAI_COMPATIBLE);
        assertThat(response.ingestionAiModel()).isEqualTo("gemini-2.5-flash");
        assertThat(response.ingestionVisionModel()).isEqualTo("qwen2.5vl:7b");
        assertThat(response.toString()).doesNotContain("secret-token");
        assertThat(response.toString()).doesNotContain("ingestion-secret-token");
    }

    @Test
    void rejectsCustomIngestionBaseUrlWithoutIngestionApiKey() {
        User user = new User("student@example.com", "hash", "Student");
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));

        // Public IP literal: CloudUrlValidator needs no DNS lookup for it.
        assertThatThrownBy(() -> service.update("student@example.com", new AiSettingsUpdateRequest(
                AiProvider.OLLAMA,
                "qwen3:8b",
                null,
                null,
                null,
                false,
                AiProvider.OPENAI_COMPATIBLE,
                "https://93.184.216.34/v1",
                null,
                "custom-model",
                null,
                false)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("ingestion API key must be configured");
        assertThat(user.getIngestionAiBaseUrl()).isNull();
    }

    @Test
    void rejectsClearingIngestionApiKeyWhileCustomBaseUrlIsStored() {
        User user = new User("student@example.com", "hash", "Student");
        user.setIngestionAiBaseUrl("https://93.184.216.34/v1");
        user.setIngestionAiApiKey(encryptionService.encrypt("user-ingestion-key"));
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.update("student@example.com", new AiSettingsUpdateRequest(
                AiProvider.OLLAMA,
                "qwen3:8b",
                null,
                null,
                null,
                false,
                AiProvider.OPENAI_COMPATIBLE,
                null,
                null,
                null,
                null,
                true)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("ingestion API key must be configured");
    }

    @Test
    void rejectsInternalUrlsForCloudAndIngestionEndpoints() {
        User user = new User("student@example.com", "hash", "Student");
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.update("student@example.com", new AiSettingsUpdateRequest(
                AiProvider.OLLAMA,
                "qwen3:8b",
                null,
                null,
                null,
                false,
                AiProvider.OPENAI_COMPATIBLE,
                "http://169.254.169.254/latest/meta-data",
                "key",
                "gemini-2.5-flash",
                null,
                false)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Ingestion AI base URL");

        assertThatThrownBy(() -> service.update("student@example.com", new AiSettingsUpdateRequest(
                AiProvider.OPENAI_COMPATIBLE,
                "qwen3:8b",
                "http://localhost:8080/v1",
                "key",
                "model-x",
                false,
                null,
                null,
                null,
                null,
                null,
                null)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Cloud base URL");
    }
}
