package com.duy.edupath.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "preferred_ai_provider", nullable = false, length = 30)
    private String preferredAiProvider = "OLLAMA";

    @Column(name = "ollama_model", nullable = false, length = 100)
    private String ollamaModel = "qwen3:8b";

    @Column(name = "cloud_base_url", length = 255)
    private String cloudBaseUrl;

    @Column(name = "cloud_api_key", length = 512)
    private String cloudApiKey;

    @Column(name = "cloud_model", length = 100)
    private String cloudModel = "gemini-2.5-flash";

    @Column(name = "ingestion_ai_provider", nullable = false, length = 30)
    private String ingestionAiProvider = "OPENAI_COMPATIBLE";

    @Column(name = "ingestion_ai_base_url", length = 255)
    private String ingestionAiBaseUrl;

    @Column(name = "ingestion_ai_api_key", length = 512)
    private String ingestionAiApiKey;

    @Column(name = "ingestion_ai_model", length = 100)
    private String ingestionAiModel;

    @Column(name = "ingestion_vision_model", length = 100)
    private String ingestionVisionModel;

    @Column(name = "current_streak", nullable = false)
    private int currentStreak;

    @Column(name = "total_xp", nullable = false)
    private int totalXp;

    @Column(name = "last_study_date")
    private LocalDate lastStudyDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public User(String email, String passwordHash, String fullName) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
    }
}
