package com.duy.edupath.auth;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me/ai-settings")
public class UserAiSettingsController {

    private final AiSettingsService aiSettingsService;

    public UserAiSettingsController(AiSettingsService aiSettingsService) {
        this.aiSettingsService = aiSettingsService;
    }

    @GetMapping
    public AiSettingsResponse get(Authentication authentication) {
        return aiSettingsService.get(authentication.getName());
    }

    @PutMapping
    public AiSettingsResponse update(
            Authentication authentication,
            @Valid @RequestBody AiSettingsUpdateRequest request) {
        return aiSettingsService.update(authentication.getName(), request);
    }
}
