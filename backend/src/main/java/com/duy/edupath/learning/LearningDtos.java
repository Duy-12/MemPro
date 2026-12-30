package com.duy.edupath.learning;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class LearningDtos {

    private LearningDtos() {
    }

    public record QuestionDto(
            UUID id,
            String questionType,
            int difficultyLevel,
            String promptMarkdown,
            Map<String, Object> optionsJson,
            String flashcardBack) {
    }

    public record StartSessionResponse(
            UUID sessionId,
            UUID nodeId,
            UUID courseId,
            String nodeTitle,
            String summaryMarkdown,
            boolean isBossNode,
            int heartsRemaining,
            int xpEarned,
            String status,
            List<QuestionDto> questions) {
    }

    public record SubmitAttemptRequest(
            @NotNull UUID questionId,
            @NotBlank String userResponse) {
    }

    public record AttemptResponse(
            UUID attemptId,
            UUID questionId,
            boolean isPassed,
            int heartsRemaining,
            int xpEarned,
            String sessionStatus,
            String correctAnswer,
            String explanationMarkdown,
            String aiFeedbackCorrect,
            String aiFeedbackMissing,
            String summaryMarkdown) {
    }

    public record CompleteSessionResponse(
            UUID sessionId,
            String sessionStatus,
            int xpEarned,
            int totalXp,
            int currentStreak,
            int heartsRemaining,
            int masteryLevel,
            Instant nextReviewAt,
            UUID unlockedNodeId) {
    }
}
