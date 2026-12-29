package com.duy.edupath.learning;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "user_node_progress", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "node_id"}))
@Getter
@Setter
@NoArgsConstructor
public class UserNodeProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "node_id", nullable = false)
    private UUID nodeId;

    @Column(nullable = false, length = 30)
    private String status = "LOCKED";

    @Column(name = "mastery_level", nullable = false)
    private int masteryLevel;

    @Column(name = "ease_factor", nullable = false)
    private double easeFactor = 2.5d;

    @Column(name = "interval_days", nullable = false)
    private int intervalDays;

    @Column(nullable = false)
    private int repetitions;

    @Column(name = "next_review_at")
    private Instant nextReviewAt;
}
