package com.duy.edupath.learning;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "user_question_attempts")
@Getter
@Setter
@NoArgsConstructor
public class UserQuestionAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    @Column(name = "user_response", nullable = false)
    private String userResponse;

    @Column(name = "is_passed", nullable = false)
    private boolean isPassed;

    @Column(name = "ai_feedback_correct")
    private String aiFeedbackCorrect;

    @Column(name = "ai_feedback_missing")
    private String aiFeedbackMissing;

    @Column(name = "attempted_at", nullable = false, updatable = false)
    private Instant attemptedAt = Instant.now();
}
