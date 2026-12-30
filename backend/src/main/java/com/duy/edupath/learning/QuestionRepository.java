package com.duy.edupath.learning;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionRepository extends JpaRepository<Question, UUID> {

    List<Question> findAllByNodeId(UUID nodeId);

    List<Question> findAllByNodeIdIn(List<UUID> nodeIds);
}
