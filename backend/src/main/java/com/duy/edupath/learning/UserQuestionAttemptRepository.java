package com.duy.edupath.learning;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserQuestionAttemptRepository extends JpaRepository<UserQuestionAttempt, UUID> {

    List<UserQuestionAttempt> findAllBySessionIdOrderByAttemptedAt(UUID sessionId);
}
