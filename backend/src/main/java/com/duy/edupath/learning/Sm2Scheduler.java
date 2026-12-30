package com.duy.edupath.learning;

import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class Sm2Scheduler {

    private static final double MIN_EASE_FACTOR = 1.3d;

    public Sm2Result schedule(double currentEaseFactor, int currentIntervalDays, int currentRepetitions, int quality, Instant now) {
        int clampedQuality = Math.max(0, Math.min(5, quality));
        double easeFactor = Math.max(MIN_EASE_FACTOR, currentEaseFactor);
        int repetitions = Math.max(0, currentRepetitions);
        int intervalDays;

        if (clampedQuality < 3) {
            repetitions = 0;
            intervalDays = 1;
        } else {
            repetitions += 1;
            if (repetitions == 1) {
                intervalDays = 1;
            } else if (repetitions == 2) {
                intervalDays = 6;
            } else {
                intervalDays = Math.max(1, (int) Math.round(Math.max(1, currentIntervalDays) * easeFactor));
            }
            easeFactor = easeFactor + (0.1d - (5 - clampedQuality) * (0.08d + (5 - clampedQuality) * 0.02d));
            easeFactor = Math.max(MIN_EASE_FACTOR, Math.round(easeFactor * 100.0d) / 100.0d);
        }

        int masteryLevel = Math.min(5, repetitions);
        Instant nextReviewAt = now.plus(Duration.ofDays(intervalDays));
        return new Sm2Result(easeFactor, intervalDays, repetitions, masteryLevel, nextReviewAt);
    }

    public record Sm2Result(
            double easeFactor,
            int intervalDays,
            int repetitions,
            int masteryLevel,
            Instant nextReviewAt) {
    }
}
