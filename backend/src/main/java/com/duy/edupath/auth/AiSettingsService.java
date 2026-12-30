package com.duy.edupath.auth;

import com.duy.edupath.config.CloudUrlValidator;
import com.duy.edupath.config.SecretEncryptionService;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AiSettingsService {

    private final UserRepository userRepository;
    private final SecretEncryptionService encryptionService;
    private final boolean allowLocalCloudEndpoints;

    public AiSettingsService(
            UserRepository userRepository,
            SecretEncryptionService encryptionService,
            @Value("${app.ai.allow-local-cloud-endpoints:false}") boolean allowLocalCloudEndpoints) {
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
        this.allowLocalCloudEndpoints = allowLocalCloudEndpoints;
    }

    @Transactional(readOnly = true)
    public AiSettingsResponse get(String email) {
        return toResponse(findUser(email));
    }

    @Transactional
    public AiSettingsResponse update(String email, AiSettingsUpdateRequest request) {
        User user = findUser(email);
        String baseUrl = request.cloudBaseUrl() == null
                ? user.getCloudBaseUrl()
                : trimToNull(request.cloudBaseUrl());
        String cloudModel = request.cloudModel() == null
                ? user.getCloudModel()
                : trimToNull(request.cloudModel());
        String apiKey = trimToNull(request.cloudApiKey());
        String ollamaModel = request.ollamaModel() == null
                ? user.getOllamaModel()
                : trimToNull(request.ollamaModel());
        if (request.clearCloudApiKey()) {
            user.setCloudApiKey(null);
        } else if (apiKey != null) {
            user.setCloudApiKey(encryptionService.encrypt(apiKey));
        }
        if (baseUrl != null) {
            validateCloudBaseUrl(baseUrl, "Cloud base URL");
        }
        if (request.preferredAiProvider() == AiProvider.OPENAI_COMPATIBLE) {
            validateCloudConfiguration(baseUrl, cloudModel, "Cloud");
            if (user.getCloudApiKey() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "A cloud API key must be configured for the selected provider.");
            }
        }

        AiProvider ingestionProvider = request.ingestionAiProvider() == null
                ? AiProvider.valueOf(user.getIngestionAiProvider())
                : request.ingestionAiProvider();
        String ingestionBaseUrl = request.ingestionAiBaseUrl() == null
                ? user.getIngestionAiBaseUrl()
                : trimToNull(request.ingestionAiBaseUrl());
        String ingestionModel = request.ingestionAiModel() == null
                ? user.getIngestionAiModel()
                : trimToNull(request.ingestionAiModel());
        String ingestionVisionModel = request.ingestionVisionModel() == null
                ? user.getIngestionVisionModel()
                : trimToNull(request.ingestionVisionModel());
        String ingestionApiKey = trimToNull(request.ingestionAiApiKey());
        boolean hasIngestionApiKey = !Boolean.TRUE.equals(request.clearIngestionAiApiKey())
                && (ingestionApiKey != null || user.getIngestionAiApiKey() != null);
        if (ingestionBaseUrl != null) {
            validateCloudBaseUrl(ingestionBaseUrl, "Ingestion AI base URL");
        }
        if (ingestionProvider == AiProvider.OPENAI_COMPATIBLE
                && ingestionBaseUrl != null
                && !hasIngestionApiKey) {
            // A custom ingestion endpoint must use the user's own key; the
            // server key is only used with the server default endpoint
            // (leave the base URL empty to use it).
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "An ingestion API key must be configured when a custom ingestion base URL is set. "
                            + "Set your own ingestion API key, clear the ingestion base URL to use the "
                            + "server default endpoint, or switch the ingestion provider to OLLAMA.");
        }
        if (Boolean.TRUE.equals(request.clearIngestionAiApiKey())) {
            user.setIngestionAiApiKey(null);
        } else if (ingestionApiKey != null) {
            user.setIngestionAiApiKey(encryptionService.encrypt(ingestionApiKey));
        }

        user.setPreferredAiProvider(request.preferredAiProvider().name());
        if (ollamaModel != null) {
            user.setOllamaModel(ollamaModel);
        }
        user.setCloudBaseUrl(baseUrl);
        user.setCloudModel(cloudModel);
        user.setIngestionAiProvider(ingestionProvider.name());
        user.setIngestionAiBaseUrl(ingestionBaseUrl);
        user.setIngestionAiModel(ingestionModel);
        user.setIngestionVisionModel(ingestionVisionModel);
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public User findUser(String email) {
        return userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new UsernameNotFoundException("User account was not found."));
    }

    private void validateCloudConfiguration(String baseUrl, String model, String label) {
        if (baseUrl == null || model == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, label + " base URL and model are required for the selected provider.");
        }
        validateCloudBaseUrl(baseUrl, label + " base URL");
    }

    private void validateCloudBaseUrl(String baseUrl, String label) {
        try {
            CloudUrlValidator.validate(baseUrl, allowLocalCloudEndpoints);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + ": " + exception.getMessage());
        }
    }

    private AiSettingsResponse toResponse(User user) {
        return new AiSettingsResponse(
                AiProvider.valueOf(user.getPreferredAiProvider()),
                user.getOllamaModel(),
                user.getCloudBaseUrl(),
                user.getCloudModel(),
                user.getCloudApiKey() != null,
                AiProvider.valueOf(user.getIngestionAiProvider()),
                user.getIngestionAiBaseUrl(),
                user.getIngestionAiModel(),
                user.getIngestionVisionModel(),
                user.getIngestionAiApiKey() != null);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
