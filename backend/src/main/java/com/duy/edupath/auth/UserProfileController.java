package com.duy.edupath.auth;

import java.time.LocalDate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
public class UserProfileController {

    private final AiSettingsService aiSettingsService;

    public UserProfileController(AiSettingsService aiSettingsService) {
        this.aiSettingsService = aiSettingsService;
    }

    @GetMapping("/profile")
    public UserProfileResponse profile(Authentication authentication) {
        User user = aiSettingsService.findUser(authentication.getName());
        return new UserProfileResponse(
                user.getEmail(),
                user.getFullName(),
                user.getCurrentStreak(),
                user.getTotalXp(),
                user.getLastStudyDate());
    }

    public record UserProfileResponse(
            String email,
            String fullName,
            int currentStreak,
            int totalXp,
            LocalDate lastStudyDate) {
    }
}
