package com.duy.edupath.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.duy.edupath.config.SecretEncryptionService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class AiSettingsServiceTest {

    private final UserRepository userRepository = Mockito.mock(UserRepository.class);
    private final SecretEncryptionService encryptionService =
            new SecretEncryptionService("unit-test-encryption-key-with-at-least-32-bytes");
    private final AiSettingsService service = new AiSettingsService(userRepository, encryptionService);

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
                false));

        assertThat(user.getCloudApiKey()).isNotEqualTo("secret-token");
        assertThat(encryptionService.decrypt(user.getCloudApiKey())).isEqualTo("secret-token");
        assertThat(response.hasCloudApiKey()).isTrue();
        assertThat(response.toString()).doesNotContain("secret-token");
    }
}
