package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.duy.edupath.auth.User;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.openai.OpenAiChatModel;

class DynamicAiClientFactoryTest {

    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai";

    private final SecretEncryptionService encryptionService =
            new SecretEncryptionService("unit-test-encryption-key-with-at-least-32-bytes");
    private final DynamicAiClientFactory factory = createFactory("server-ingestion-key", false);

    private DynamicAiClientFactory createFactory(String defaultIngestionApiKey, boolean allowLocalEndpoints) {
        return new DynamicAiClientFactory(
                "http://localhost:11434",
                "qwen3:8b",
                "qwen2.5vl:7b",
                GEMINI_BASE_URL,
                defaultIngestionApiKey,
                "gemini-2.5-flash",
                "OPENAI_COMPATIBLE",
                "",
                "",
                "",
                allowLocalEndpoints,
                encryptionService);
    }

    @Test
    void usesOllamaQwen3ForStudyClientByDefault() {
        User user = new User("student@example.com", "hash", "Student");
        user.setOllamaModel("qwen3:8b");

        var chatModel = factory.getStudyClient(user);

        assertThat(chatModel).isInstanceOf(OllamaChatModel.class);
        assertThat(chatModel.getDefaultOptions().getModel()).isEqualTo("qwen3:8b");
    }

    @Test
    void usesCloudGeminiForIngestionAndVisionByDefault() {
        User user = new User("student@example.com", "hash", "Student");

        var ingestionModel = factory.getIngestionClient(user);
        var visionModel = factory.getVisionClient(user);

        assertThat(ingestionModel).isInstanceOf(OpenAiChatModel.class);
        assertThat(ingestionModel.getDefaultOptions().getModel()).isEqualTo("gemini-2.5-flash");
        assertThat(visionModel).isInstanceOf(OpenAiChatModel.class);
        assertThat(visionModel.getDefaultOptions().getModel()).isEqualTo("gemini-2.5-flash");
    }

    @Test
    void usesCloudEnvDefaultsWhenIngestionOverridesAreBlank() {
        DynamicAiClientFactory cloudDefaultFactory = new DynamicAiClientFactory(
                "http://localhost:11434",
                "qwen3:8b",
                "qwen2.5vl:7b",
                GEMINI_BASE_URL,
                "cloud-env-key",
                "gemini-2.5-flash",
                "OPENAI_COMPATIBLE",
                "",
                "",
                "",
                false,
                encryptionService);
        User user = new User("student@example.com", "hash", "Student");

        assertThat(cloudDefaultFactory.getStudyClient(user)).isInstanceOf(OllamaChatModel.class);
        assertThat(cloudDefaultFactory.getStudyClient(user).getDefaultOptions().getModel()).isEqualTo("qwen3:8b");
        assertThat(cloudDefaultFactory.getIngestionClient(user)).isInstanceOf(OpenAiChatModel.class);
        assertThat(cloudDefaultFactory.getIngestionClient(user).getDefaultOptions().getModel()).isEqualTo("gemini-2.5-flash");
        assertThat(cloudDefaultFactory.getVisionClient(user)).isInstanceOf(OpenAiChatModel.class);
        assertThat(cloudDefaultFactory.getVisionClient(user).getDefaultOptions().getModel()).isEqualTo("gemini-2.5-flash");
    }

    @Test
    void fallsBackToOllamaVisionModelInOfflineMode() {
        User user = new User("student@example.com", "hash", "Student");
        user.setOllamaModel("qwen3:8b");
        user.setIngestionAiProvider("OLLAMA");

        var ingestionModel = factory.getIngestionClient(user);
        var visionModel = factory.getVisionClient(user);

        assertThat(ingestionModel).isInstanceOf(OllamaChatModel.class);
        assertThat(ingestionModel.getDefaultOptions().getModel()).isEqualTo("qwen3:8b");
        assertThat(visionModel).isInstanceOf(OllamaChatModel.class);
        assertThat(visionModel.getDefaultOptions().getModel()).isEqualTo("qwen2.5vl:7b");
    }

    @Test
    void supportsUserSpecificIngestionOverride() {
        User user = new User("student@example.com", "hash", "Student");
        user.setIngestionAiProvider("OPENAI_COMPATIBLE");
        user.setIngestionAiBaseUrl("https://api.example.com/v1");
        user.setIngestionAiModel("custom-vision-model");
        user.setIngestionAiApiKey(encryptionService.encrypt("user-ingestion-key"));

        var visionModel = factory.getVisionClient(user);

        assertThat(visionModel).isInstanceOf(OpenAiChatModel.class);
        assertThat(visionModel.getDefaultOptions().getModel()).isEqualTo("custom-vision-model");
    }

    @Test
    void rejectsCustomIngestionBaseUrlWithoutUserKeyInsteadOfUsingServerKey() {
        // The factory holds a server key; a user-supplied base URL without a
        // user key must fail fast rather than send the server key to it.
        User user = new User("student@example.com", "hash", "Student");
        user.setIngestionAiProvider("OPENAI_COMPATIBLE");
        user.setIngestionAiBaseUrl("https://93.184.216.34/v1");
        user.setIngestionAiModel("custom-model");

        assertThatThrownBy(() -> factory.getIngestionClient(user))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("own ingestion API key");
        assertThatThrownBy(() -> factory.getVisionClient(user))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("own ingestion API key");
    }

    @Test
    void rejectsStudyCloudWithoutUserKeyEvenWhenServerKeyExists() {
        User user = new User("student@example.com", "hash", "Student");
        user.setPreferredAiProvider("OPENAI_COMPATIBLE");
        user.setCloudBaseUrl("https://93.184.216.34/v1");
        user.setCloudModel("model-x");

        assertThatThrownBy(() -> factory.getStudyClient(user))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("incomplete");
    }

    @Test
    void fallsBackToLegacyCloudSettingsWhenNoServerIngestionKeyExists() {
        DynamicAiClientFactory noServerKeyFactory = createFactory("", false);
        User user = new User("student@example.com", "hash", "Student");
        user.setCloudBaseUrl("https://api.example.com/v1");
        user.setCloudModel("legacy-model");
        user.setCloudApiKey(encryptionService.encrypt("legacy-key"));

        var ingestionModel = noServerKeyFactory.getIngestionClient(user);

        assertThat(ingestionModel).isInstanceOf(OpenAiChatModel.class);
        assertThat(ingestionModel.getDefaultOptions().getModel()).isEqualTo("legacy-model");
    }

    @Test
    void failsFastWhenCloudIngestionKeyIsMissing() {
        DynamicAiClientFactory noServerKeyFactory = createFactory("", false);
        User user = new User("student@example.com", "hash", "Student");

        assertThatThrownBy(() -> noServerKeyFactory.getIngestionClient(user))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OLLAMA");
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

    @Test
    void blocksSsrfTargetsWhenCreatingCloudClient() {
        String[] blockedUrls = {
                "http://127.0.0.1:8080/v1",
                "http://localhost:11434/v1",
                "http://169.254.169.254/latest/meta-data",
                "http://10.0.0.1/v1",
                "http://192.168.1.1/v1",
                "http://172.16.0.1/v1",
                "http://metadata.google.internal/v1",
                "http://host.docker.internal:11434/v1",
                "http://[::1]:8080/v1",
                "http://[::ffff:127.0.0.1]:8080/v1",
                "http://2130706433/v1",
                "http://user:pass@api.example.com/v1",
                "https://api.example.com/v1?redirect=http://127.0.0.1",
                "file:///etc/passwd"
        };
        for (String url : blockedUrls) {
            User user = new User("student@example.com", "hash", "Student");
            user.setPreferredAiProvider("OPENAI_COMPATIBLE");
            user.setCloudBaseUrl(url);
            user.setCloudModel("model-x");
            user.setCloudApiKey(encryptionService.encrypt("test-key"));

            assertThatThrownBy(() -> factory.getStudyClient(user))
                    .as("Expected URL to be rejected: %s", url)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void sendsCloudRequestToConfiguredApiPrefixExactlyOnce() throws Exception {
        DynamicAiClientFactory localFactory = createFactory("server-ingestion-key", true);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<String> path = new AtomicReference<>();
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            exchange.getRequestBody().readAllBytes();
            byte[] response = """
                    {"id":"test","object":"chat.completion","created":1,"model":"model-x",
                    "choices":[{"index":0,"message":{"role":"assistant","content":"ok"},"finish_reason":"stop"}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            for (String prefix : new String[]{"", "/v1", "/v1/", "/openai/v1beta"}) {
                User user = new User("student@example.com", "hash", "Student");
                user.setPreferredAiProvider("OPENAI_COMPATIBLE");
                user.setCloudBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + prefix);
                user.setCloudModel("model-x");
                user.setCloudApiKey(encryptionService.encrypt("test-key"));
                assertThat(localFactory.forUser(user).call("hello")).isEqualTo("ok");
                String expected = prefix.isEmpty() ? "/v1" : prefix.replaceAll("/+$", "");
                assertThat(path.get()).isEqualTo(expected + "/chat/completions");
            }
        } finally {
            server.stop(0);
        }
    }
}
