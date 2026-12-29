package com.duy.edupath.auth;

public record AiSettingsResponse(
        AiProvider preferredAiProvider,
        String ollamaModel,
        String cloudBaseUrl,
        String cloudModel,
        boolean hasCloudApiKey) {
}
