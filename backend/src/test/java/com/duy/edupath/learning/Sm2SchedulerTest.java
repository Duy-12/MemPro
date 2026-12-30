package com.duy.edupath.learning;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class Sm2SchedulerTest {

    private final Sm2Scheduler scheduler = new Sm2Scheduler();
    private final Instant now = Instant.parse("2026-12-30T00:00:00Z");

    @Test
    void firstSuccessfulReviewSchedulesNextDay() {
        var result = scheduler.schedule(2.5, 0, 0, 5, now);

        assertThat(result.repetitions()).isEqualTo(1);
        assertThat(result.intervalDays()).isEqualTo(1);
        assertThat(result.masteryLevel()).isEqualTo(1);
        assertThat(result.easeFactor()).isEqualTo(2.6);
        assertThat(result.nextReviewAt()).isEqualTo(now.plus(Duration.ofDays(1)));
    }

    @Test
    void secondSuccessfulReviewSchedulesSixDays() {
        var result = scheduler.schedule(2.6, 1, 1, 4, now);

        assertThat(result.repetitions()).isEqualTo(2);
        assertThat(result.intervalDays()).isEqualTo(6);
        assertThat(result.easeFactor()).isEqualTo(2.6);
        assertThat(result.nextReviewAt()).isEqualTo(now.plus(Duration.ofDays(6)));
    }

    @Test
    void laterReviewsMultiplyIntervalByEaseFactor() {
        var result = scheduler.schedule(2.5, 6, 2, 3, now);

        assertThat(result.repetitions()).isEqualTo(3);
        assertThat(result.intervalDays()).isEqualTo(15);
        assertThat(result.masteryLevel()).isEqualTo(3);
        assertThat(result.easeFactor()).isEqualTo(2.36);
    }

    @Test
    void failedQualityResetsRepetitionsAndInterval() {
        var result = scheduler.schedule(2.5, 15, 3, 2, now);

        assertThat(result.repetitions()).isZero();
        assertThat(result.intervalDays()).isEqualTo(1);
        assertThat(result.masteryLevel()).isZero();
    }

    @Test
    void easeFactorNeverDropsBelowFloorAndQualityIsClamped() {
        var result = scheduler.schedule(1.3, 6, 2, 3, now);
        assertThat(result.easeFactor()).isEqualTo(1.3);

        var clamped = scheduler.schedule(2.5, 0, 0, 99, now);
        assertThat(clamped.easeFactor()).isEqualTo(2.6);
    }
}
