package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SecretEncryptionServiceTest {

    private final SecretEncryptionService encryptionService =
            new SecretEncryptionService("unit-test-encryption-key-with-at-least-32-bytes");

    @Test
    void encryptsWithRandomizedCiphertextAndDecryptsOriginalSecret() {
        String firstCiphertext = encryptionService.encrypt("cloud-secret");
        String secondCiphertext = encryptionService.encrypt("cloud-secret");

        assertThat(firstCiphertext).isNotEqualTo("cloud-secret").isNotEqualTo(secondCiphertext);
        assertThat(encryptionService.decrypt(firstCiphertext)).isEqualTo("cloud-secret");
    }
}
