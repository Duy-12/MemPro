package com.duy.edupath.course;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duy.edupath.auth.AiSettingsService;
import com.duy.edupath.auth.User;
import com.duy.edupath.course.CourseDtos.CreateCourseRequest;
import com.duy.edupath.course.CourseDtos.ReorderSkillTreeRequest;
import com.duy.edupath.course.CourseDtos.UnitOrderItem;
import com.duy.edupath.course.CourseDtos.UpdateCourseRequest;
import com.duy.edupath.learning.Question;
import com.duy.edupath.learning.QuestionRepository;
import com.duy.edupath.learning.UserNodeProgress;
import com.duy.edupath.learning.UserNodeProgressRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class CourseServiceTest {

    private static final String EMAIL = "student@example.com";

    private CourseRepository courseRepository;
    private UnitRepository unitRepository;
    private LessonNodeRepository nodeRepository;
    private QuestionRepository questionRepository;
    private UserNodeProgressRepository progressRepository;
    private AiSettingsService aiSettingsService;
    private CourseService service;

    private User user;
    private Course course;
    private Unit unit1;
    private Unit unit2;
    private LessonNode node1;
    private LessonNode node2;
    private LessonNode node3;
    private List<Unit> units;
    private List<LessonNode> nodes;
    private List<UserNodeProgress> progressList;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        unitRepository = mock(UnitRepository.class);
        nodeRepository = mock(LessonNodeRepository.class);
        questionRepository = mock(QuestionRepository.class);
        progressRepository = mock(UserNodeProgressRepository.class);
        aiSettingsService = mock(AiSettingsService.class);
        service = new CourseService(courseRepository, unitRepository, nodeRepository,
                questionRepository, progressRepository, aiSettingsService);

        user = new User(EMAIL, "hash", "Student");
        user.setId(UUID.randomUUID());
        course = new Course();
        course.setId(UUID.randomUUID());
        course.setOwnerId(user.getId());
        course.setTitle("Algorithms");
        unit1 = unit("Unit 1", 0);
        unit2 = unit("Unit 2", 1);
        node1 = node(unit1.getId(), "Node 1", 0, false, null);
        node2 = node(unit1.getId(), "Node 2", 1, true, node1.getId());
        node3 = node(unit2.getId(), "Node 3", 0, true, node2.getId());
        units = new ArrayList<>(List.of(unit1, unit2));
        nodes = new ArrayList<>(List.of(node1, node2, node3));
        progressList = new ArrayList<>();

        when(aiSettingsService.findUser(EMAIL)).thenReturn(user);
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        when(courseRepository.findByIdForUpdate(course.getId())).thenReturn(Optional.of(course));
        when(courseRepository.findAllByOwnerId(user.getId())).thenReturn(List.of(course));
        when(unitRepository.findAllByCourseIdOrderByOrderIndex(course.getId())).thenAnswer(call ->
                units.stream().sorted(Comparator.comparingInt(Unit::getOrderIndex)).toList());
        when(nodeRepository.findAllByUnitIdInOrderByOrderIndex(any())).thenAnswer(call ->
                nodes.stream().sorted(Comparator.comparingInt(LessonNode::getOrderIndex)).toList());
        when(questionRepository.findAllByNodeIdIn(any())).thenReturn(List.of(question(node1.getId())));
        when(progressRepository.findAllByUserId(user.getId())).thenAnswer(call -> List.copyOf(progressList));
        when(unitRepository.saveAllAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(nodeRepository.saveAllAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    private Unit unit(String title, int orderIndex) {
        Unit created = new Unit();
        created.setId(UUID.randomUUID());
        created.setCourseId(course.getId());
        created.setTitle(title);
        created.setOrderIndex(orderIndex);
        return created;
    }

    private LessonNode node(UUID unitId, String title, int orderIndex, boolean boss, UUID prerequisiteId) {
        LessonNode created = new LessonNode();
        created.setId(UUID.randomUUID());
        created.setUnitId(unitId);
        created.setTitle(title);
        created.setSummaryMarkdown("Summary " + title);
        created.setOrderIndex(orderIndex);
        created.setBossNode(boss);
        created.setPrerequisiteNodeId(prerequisiteId);
        return created;
    }

    private Question question(UUID nodeId) {
        Question created = new Question();
        created.setId(UUID.randomUUID());
        created.setNodeId(nodeId);
        created.setQuestionType("MCQ");
        created.setPromptMarkdown("Prompt");
        created.setCorrectAnswer("4");
        return created;
    }

    private UserNodeProgress progress(UUID nodeId, String status, Instant nextReviewAt) {
        UserNodeProgress progress = new UserNodeProgress();
        progress.setId(UUID.randomUUID());
        progress.setUserId(user.getId());
        progress.setNodeId(nodeId);
        progress.setStatus(status);
        progress.setNextReviewAt(nextReviewAt);
        progressList.add(progress);
        return progress;
    }

    @Test
    void listCoursesCountsCompletedAndCrackedOnlyForCompletedNodes() {
        progress(node1.getId(), "COMPLETED", Instant.now().minus(Duration.ofDays(1)));
        progress(node2.getId(), "UNLOCKED", Instant.now().minus(Duration.ofDays(1)));

        var result = service.listCourses(EMAIL);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).unitCount()).isEqualTo(2);
        assertThat(result.get(0).nodeCount()).isEqualTo(3);
        assertThat(result.get(0).completedNodeCount()).isEqualTo(1);
        assertThat(result.get(0).crackedNodeCount()).isEqualTo(1);
    }

    @Test
    void skillTreeResolvesSequentialStatusesAndCrackedFlag() {
        progress(node1.getId(), "COMPLETED", Instant.now().minus(Duration.ofHours(1)));

        var tree = service.getSkillTree(EMAIL, course.getId());

        var first = tree.units().get(0).nodes();
        assertThat(first.get(0).status()).isEqualTo("COMPLETED");
        assertThat(first.get(0).isCracked()).isTrue();
        assertThat(first.get(0).questionCount()).isEqualTo(1);
        assertThat(first.get(1).status()).isEqualTo("UNLOCKED");
        assertThat(first.get(1).isBossNode()).isTrue();
        assertThat(tree.units().get(1).nodes().get(0).status()).isEqualTo("LOCKED");
    }

    @Test
    void skillTreeIgnoresStaleUnlockedStatusAfterReorder() {
        progress(node3.getId(), "UNLOCKED", null);

        var tree = service.getSkillTree(EMAIL, course.getId());

        assertThat(tree.units().get(1).nodes().get(0).status()).isEqualTo("LOCKED");
    }

    @Test
    void otherUsersCourseIsNotFoundForReadUpdateDeleteAndReorder() {
        course.setOwnerId(UUID.randomUUID());

        assertThatThrownBy(() -> service.getSkillTree(EMAIL, course.getId()))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        assertThatThrownBy(() -> service.updateCourse(
                EMAIL, course.getId(), new UpdateCourseRequest("New", null, null)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        assertThatThrownBy(() -> service.deleteCourse(EMAIL, course.getId()))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        assertThatThrownBy(() -> service.reorderSkillTree(EMAIL, course.getId(),
                new ReorderSkillTreeRequest(List.of(new UnitOrderItem(unit1.getId(), List.of())))))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        verify(courseRepository, never()).delete(any(Course.class));
    }

    @Test
    void createCourseTrimsFieldsAndAssignsOwner() {
        when(courseRepository.save(any(Course.class))).thenAnswer(call -> {
            Course saved = call.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        var created = service.createCourse(EMAIL, new CreateCourseRequest("  Physics  ", " PHY101 ", "  "));

        assertThat(created.title()).isEqualTo("Physics");
        assertThat(created.courseCode()).isEqualTo("PHY101");
        assertThat(created.description()).isNull();
        assertThat(created.isPublic()).isFalse();
    }

    @Test
    void reorderRebuildsPrerequisiteChainAndBossFlagsAcrossUnits() {
        // Move node3 into unit1 first, swap unit order: unit2 (node2) then unit1 (node3, node1).
        var request = new ReorderSkillTreeRequest(List.of(
                new UnitOrderItem(unit2.getId(), List.of(node2.getId())),
                new UnitOrderItem(unit1.getId(), List.of(node3.getId(), node1.getId()))));

        var tree = service.reorderSkillTree(EMAIL, course.getId(), request);

        assertThat(unit2.getOrderIndex()).isZero();
        assertThat(unit1.getOrderIndex()).isEqualTo(1);
        assertThat(node2.getUnitId()).isEqualTo(unit2.getId());
        assertThat(node2.getPrerequisiteNodeId()).isNull();
        assertThat(node2.isBossNode()).isTrue();
        assertThat(node3.getUnitId()).isEqualTo(unit1.getId());
        assertThat(node3.getOrderIndex()).isZero();
        assertThat(node3.getPrerequisiteNodeId()).isEqualTo(node2.getId());
        assertThat(node3.isBossNode()).isFalse();
        assertThat(node1.getOrderIndex()).isEqualTo(1);
        assertThat(node1.getPrerequisiteNodeId()).isEqualTo(node3.getId());
        assertThat(node1.isBossNode()).isTrue();
        assertThat(tree.units().get(0).id()).isEqualTo(unit2.getId());
        assertThat(tree.units().get(0).nodes().get(0).status()).isEqualTo("UNLOCKED");
        assertThat(tree.units().get(1).nodes().get(0).status()).isEqualTo("LOCKED");
    }

    @Test
    void reorderRejectsIncompleteDuplicateAndForeignPayloadsWithoutMutation() {
        var incomplete = new ReorderSkillTreeRequest(List.of(
                new UnitOrderItem(unit1.getId(), List.of(node1.getId(), node2.getId())),
                new UnitOrderItem(unit2.getId(), List.of())));
        var duplicate = new ReorderSkillTreeRequest(List.of(
                new UnitOrderItem(unit1.getId(), List.of(node1.getId(), node1.getId())),
                new UnitOrderItem(unit2.getId(), List.of(node3.getId()))));
        var foreign = new ReorderSkillTreeRequest(List.of(
                new UnitOrderItem(UUID.randomUUID(), List.of(node1.getId(), node2.getId())),
                new UnitOrderItem(unit2.getId(), List.of(node3.getId()))));

        for (var request : List.of(incomplete, duplicate, foreign)) {
            assertThatThrownBy(() -> service.reorderSkillTree(EMAIL, course.getId(), request))
                    .isInstanceOf(ResponseStatusException.class).hasMessageContaining("400");
        }
        assertThat(unit1.getOrderIndex()).isZero();
        assertThat(node2.getPrerequisiteNodeId()).isEqualTo(node1.getId());
        assertThat(node2.isBossNode()).isTrue();
        verify(unitRepository, never()).saveAllAndFlush(any());
    }
}
