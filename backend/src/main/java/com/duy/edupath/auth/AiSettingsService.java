package com.duy.edupath.auth;

import com.duy.edupath.config.SecretEncryptionService;
import java.net.URI;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AiSettingsService {

    private final UserRepository userRepository;
    private final SecretEncryptionService encryptionService;

    public AiSettingsService(UserRepository userRepository, SecretEncryptionService encryptionService) {
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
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
        if (request.preferredAiProvider() == AiProvider.OPENAI_COMPATIBLE) {
            validateCloudConfiguration(baseUrl, cloudModel);
            if (user.getCloudApiKey() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "A cloud API key must be configured for the selected provider.");
            }
        }

        user.setPreferredAiProvider(request.preferredAiProvider().name());
        if (ollamaModel != null) {
            user.setOllamaModel(ollamaModel);
        }
        user.setCloudBaseUrl(baseUrl);
        user.setCloudModel(cloudModel);
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public User findUser(String email) {
        return userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new UsernameNotFoundException("User account was not found."));
    }

    private void validateCloudConfiguration(String baseUrl, String model) {
        if (baseUrl == null || model == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cloud base URL and model are required for the selected provider.");
        }
        try {
            URI uri = URI.create(baseUrl);
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                throw new IllegalArgumentException("Invalid URL");
            }
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cloud base URL must be a valid HTTP(S) URL.");
        }
    }

    private AiSettingsResponse toResponse(User user) {
        return new AiSettingsResponse(
                AiProvider.valueOf(user.getPreferredAiProvider()),
                user.getOllamaModel(),
                user.getCloudBaseUrl(),
                user.getCloudModel(),
                user.getCloudApiKey() != null);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
