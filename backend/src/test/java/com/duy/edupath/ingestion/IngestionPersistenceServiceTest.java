package com.duy.edupath.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.duy.edupath.course.*;
import com.duy.edupath.learning.QuestionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IngestionPersistenceServiceTest {
    @Test
    void appendLinksExistingCourseAndAllGeneratedUnitsSequentially() {
        DocumentRepository documents = mock(DocumentRepository.class);
        CourseRepository courses = mock(CourseRepository.class);
        UnitRepository units = mock(UnitRepository.class);
        LessonNodeRepository nodes = mock(LessonNodeRepository.class);
        QuestionRepository questions = mock(QuestionRepository.class);
        Course course = new Course();
        course.setId(UUID.randomUUID());
        DocumentEntity document = new DocumentEntity();
        document.setId(UUID.randomUUID());
        document.setCourseId(course.getId());
        Unit existing = new Unit();
        existing.setId(UUID.randomUUID());
        existing.setOrderIndex(2);
        LessonNode last = new LessonNode();
        last.setId(UUID.randomUUID());
        when(documents.findById(document.getId())).thenReturn(Optional.of(document));
        when(courses.findByIdForUpdate(course.getId())).thenReturn(Optional.of(course));
        when(units.findAllByCourseIdOrderByOrderIndex(course.getId())).thenReturn(List.of(existing));
        when(nodes.findAllByUnitIdOrderByOrderIndex(existing.getId())).thenReturn(List.of(last));
        when(units.save(any(Unit.class))).thenAnswer(call -> {
            Unit unit = call.getArgument(0);
            unit.setId(UUID.randomUUID());
            return unit;
        });
        List<LessonNode> saved = new ArrayList<>();
        when(nodes.save(any(LessonNode.class))).thenAnswer(call -> {
            LessonNode node = call.getArgument(0);
            node.setId(UUID.randomUUID());
            saved.add(node);
            return node;
        });
        var lessons = java.util.stream.IntStream.range(0, 3)
                .mapToObj(index -> new SkillTreeAiGenerator.GeneratedLesson("Lesson " + index, "Summary", List.of()))
                .toList();
        var generated = new SkillTreeAiGenerator.GeneratedUnit("Unit", null, lessons, List.of());
        new IngestionPersistenceService(documents, courses, units, nodes, questions)
                .complete(document.getId(), List.of(generated, generated));
        assertThat(saved).hasSize(6);
        UUID previous = last.getId();
        for (int index = 0; index < saved.size(); index++) {
            assertThat(saved.get(index).getPrerequisiteNodeId()).isEqualTo(previous);
            assertThat(saved.get(index).isBossNode()).isEqualTo(index % 3 == 2);
            previous = saved.get(index).getId();
        }
        assertThat(document.getParseStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void mergeIntoUnitRepointsFollowingUnitToNewBossNode() {
        DocumentRepository documents = mock(DocumentRepository.class);
        CourseRepository courses = mock(CourseRepository.class);
        UnitRepository units = mock(UnitRepository.class);
        LessonNodeRepository nodes = mock(LessonNodeRepository.class);
        QuestionRepository questions = mock(QuestionRepository.class);
        Course course = new Course();
        course.setId(UUID.randomUUID());
        Unit target = new Unit();
        target.setId(UUID.randomUUID());
        target.setCourseId(course.getId());
        target.setOrderIndex(0);
        Unit following = new Unit();
        following.setId(UUID.randomUUID());
        following.setCourseId(course.getId());
        following.setOrderIndex(1);

        List<LessonNode> targetNodes = new ArrayList<>();
        LessonNode previous = null;
        for (int i = 0; i < 3; i++) {
            LessonNode node = new LessonNode();
            node.setId(UUID.randomUUID());
            node.setUnitId(target.getId());
            node.setTitle("Existing " + i);
            node.setOrderIndex(i);
            node.setBossNode(i == 2);
            node.setPrerequisiteNodeId(previous == null ? null : previous.getId());
            targetNodes.add(node);
            previous = node;
        }
        LessonNode oldBoss = targetNodes.get(2);
        LessonNode followingFirst = new LessonNode();
        followingFirst.setId(UUID.randomUUID());
        followingFirst.setUnitId(following.getId());
        followingFirst.setPrerequisiteNodeId(oldBoss.getId());

        DocumentEntity document = new DocumentEntity();
        document.setId(UUID.randomUUID());
        document.setCourseId(course.getId());
        document.setIngestionMode("MERGE_INTO_UNIT");
        document.setTargetUnitId(target.getId());

        when(documents.findById(document.getId())).thenReturn(Optional.of(document));
        when(courses.findByIdForUpdate(course.getId())).thenReturn(Optional.of(course));
        when(units.findByIdForUpdate(target.getId())).thenReturn(Optional.of(target));
        when(nodes.findAllByUnitIdOrderByOrderIndex(target.getId()))
                .thenAnswer(call -> List.copyOf(targetNodes));
        when(nodes.save(any(LessonNode.class))).thenAnswer(call -> {
            LessonNode node = call.getArgument(0);
            if (node.getId() == null) {
                node.setId(UUID.randomUUID());
                targetNodes.add(node);
            }
            return node;
        });
        when(nodes.findAllByPrerequisiteNodeId(oldBoss.getId())).thenAnswer(call -> {
            List<LessonNode> followers = new ArrayList<>(targetNodes.stream()
                    .filter(node -> oldBoss.getId().equals(node.getPrerequisiteNodeId()))
                    .toList());
            followers.add(followingFirst);
            return followers;
        });
        when(nodes.saveAll(any())).thenAnswer(call -> call.getArgument(0));

        var generated = new SkillTreeAiGenerator.GeneratedUnit("Merged", null,
                List.of(new SkillTreeAiGenerator.GeneratedLesson("New lesson", "Summary", List.of())),
                List.of());
        new IngestionPersistenceService(documents, courses, units, nodes, questions)
                .complete(document.getId(), List.of(generated));

        LessonNode newBoss = targetNodes.get(3);
        assertThat(newBoss.getPrerequisiteNodeId()).isEqualTo(oldBoss.getId());
        assertThat(newBoss.isBossNode()).isTrue();
        assertThat(oldBoss.isBossNode()).isFalse();
        assertThat(followingFirst.getPrerequisiteNodeId()).isEqualTo(newBoss.getId());
        assertThat(document.getParseStatus()).isEqualTo("COMPLETED");
    }
}
