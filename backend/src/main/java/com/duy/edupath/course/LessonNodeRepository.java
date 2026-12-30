package com.duy.edupath.course;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonNodeRepository extends JpaRepository<LessonNode, UUID> {

    List<LessonNode> findAllByUnitIdOrderByOrderIndex(UUID unitId);

    List<LessonNode> findAllByUnitIdInOrderByOrderIndex(List<UUID> unitIds);

    List<LessonNode> findAllByPrerequisiteNodeId(UUID prerequisiteNodeId);
}
