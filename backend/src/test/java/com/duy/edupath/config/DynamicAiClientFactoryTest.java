package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.duy.edupath.auth.User;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.openai.OpenAiChatModel;

class DynamicAiClientFactoryTest {

    private final SecretEncryptionService encryptionService =
            new SecretEncryptionService("unit-test-encryption-key-with-at-least-32-bytes");
    private final DynamicAiClientFactory factory =
            new DynamicAiClientFactory("http://localhost:11434", "qwen2.5vl:7b", encryptionService);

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

    @Test
    void sendsCloudRequestToConfiguredApiPrefixExactlyOnce() throws Exception {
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
                assertThat(factory.forUser(user).call("hello")).isEqualTo("ok");
                String expected = prefix.isEmpty() ? "/v1" : prefix.replaceAll("/+$", "");
                assertThat(path.get()).isEqualTo(expected + "/chat/completions");
            }
        } finally {
            server.stop(0);
        }
    }
}
