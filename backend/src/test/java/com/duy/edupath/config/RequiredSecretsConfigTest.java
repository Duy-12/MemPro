package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Guards against reintroducing hard-coded default secrets: required secrets
 * must come from the environment and fail fast when missing.
 */
class RequiredSecretsConfigTest {

    @Test
    void applicationYmlHasNoDefaultSecrets() throws Exception {
        String yml = readNormalized("src/main/resources/application.yml");

        assertThat(yml).contains("secret: ${APP_JWT_SECRET}");
        assertThat(yml).contains("secret: ${APP_ENCRYPTION_SECRET}");
        assertThat(yml).contains("password: ${SPRING_DATASOURCE_PASSWORD}");
        assertThat(yml).contains("secret-key: ${APP_MINIO_SECRET_KEY}");
        assertThat(yml).doesNotContain("local-development");
        assertThat(yml).doesNotContain("${APP_JWT_SECRET:");
        assertThat(yml).doesNotContain("${APP_ENCRYPTION_SECRET:");
        assertThat(yml).doesNotContain("${SPRING_DATASOURCE_PASSWORD:");
        assertThat(yml).doesNotContain("${APP_MINIO_SECRET_KEY:");
    }

    @Test
    void dockerComposeRequiresSecretsAndBindsDataPortsToLocalhost() throws Exception {
        String compose = readNormalized("../docker-compose.yml");

        assertThat(compose).contains("${POSTGRES_PASSWORD:?");
        assertThat(compose).contains("${MINIO_ROOT_PASSWORD:?");
        assertThat(compose).contains("${JWT_SECRET:?");
        assertThat(compose).contains("${APP_ENCRYPTION_SECRET:?");
        assertThat(compose).doesNotContain("${POSTGRES_PASSWORD:-");
        assertThat(compose).doesNotContain("${MINIO_ROOT_PASSWORD:-");
        assertThat(compose).doesNotContain("local-development");
        assertThat(compose).contains("127.0.0.1:5433:5432");
        assertThat(compose).contains("127.0.0.1:9000:9000");
        assertThat(compose).contains("127.0.0.1:9001:9001");
        assertThat(compose).contains("host.docker.internal:host-gateway");
    }

    @Test
    void envExampleLeavesRequiredSecretsEmpty() throws Exception {
        String envExample = readNormalized("../.env.example");

        assertThat(envExample).contains("POSTGRES_PASSWORD=\n");
        assertThat(envExample).contains("JWT_SECRET=\n");
        assertThat(envExample).contains("APP_ENCRYPTION_SECRET=\n");
        assertThat(envExample).contains("MINIO_ROOT_PASSWORD=\n");
        assertThat(envExample).doesNotContain("local-development");
    }

    private String readNormalized(String path) throws Exception {
        return Files.readString(Path.of(path)).replace("\r\n", "\n");
    }
}
