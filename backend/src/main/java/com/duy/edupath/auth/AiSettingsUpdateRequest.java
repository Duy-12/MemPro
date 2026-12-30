package com.duy.edupath.auth;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AiSettingsUpdateRequest(
        @NotNull AiProvider preferredAiProvider,
        @Size(max = 100) String ollamaModel,
        @Size(max = 255) String cloudBaseUrl,
        @Size(max = 255) String cloudApiKey,
        @Size(max = 100) String cloudModel,
        boolean clearCloudApiKey,
        AiProvider ingestionAiProvider,
        @Size(max = 255) String ingestionAiBaseUrl,
        @Size(max = 255) String ingestionAiApiKey,
        @Size(max = 100) String ingestionAiModel,
        @Size(max = 100) String ingestionVisionModel,
        Boolean clearIngestionAiApiKey) {
}
