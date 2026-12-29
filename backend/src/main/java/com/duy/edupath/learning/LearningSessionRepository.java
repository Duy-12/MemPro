package com.duy.edupath.learning;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LearningSessionRepository extends JpaRepository<LearningSession, UUID> {

    List<LearningSession> findAllByUserIdAndNodeIdOrderByStartedAtDesc(UUID userId, UUID nodeId);
}
