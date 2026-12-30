package com.duy.edupath.course;

import com.duy.edupath.auth.AiSettingsService;
import com.duy.edupath.auth.User;
import com.duy.edupath.course.CourseDtos.CourseSummaryResponse;
import com.duy.edupath.course.CourseDtos.CreateCourseRequest;
import com.duy.edupath.course.CourseDtos.LessonNodeTreeDto;
import com.duy.edupath.course.CourseDtos.ReorderSkillTreeRequest;
import com.duy.edupath.course.CourseDtos.SkillTreeResponse;
import com.duy.edupath.course.CourseDtos.UnitOrderItem;
import com.duy.edupath.course.CourseDtos.UnitTreeDto;
import com.duy.edupath.course.CourseDtos.UpdateCourseRequest;
import com.duy.edupath.learning.Question;
import com.duy.edupath.learning.QuestionRepository;
import com.duy.edupath.learning.UserNodeProgress;
import com.duy.edupath.learning.UserNodeProgressRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    private final UnitRepository unitRepository;
    private final LessonNodeRepository nodeRepository;
    private final QuestionRepository questionRepository;
    private final UserNodeProgressRepository progressRepository;
    private final AiSettingsService aiSettingsService;

    public CourseService(
            CourseRepository courseRepository,
            UnitRepository unitRepository,
            LessonNodeRepository nodeRepository,
            QuestionRepository questionRepository,
            UserNodeProgressRepository progressRepository,
            AiSettingsService aiSettingsService) {
        this.courseRepository = courseRepository;
        this.unitRepository = unitRepository;
        this.nodeRepository = nodeRepository;
        this.questionRepository = questionRepository;
        this.progressRepository = progressRepository;
        this.aiSettingsService = aiSettingsService;
    }

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> listCourses(String email) {
        User user = aiSettingsService.findUser(email);
        List<Course> courses = courseRepository.findAllByOwnerId(user.getId());
        if (courses.isEmpty()) {
            return List.of();
        }
        Map<UUID, UserNodeProgress> progressByNode = progressRepository.findAllByUserId(user.getId()).stream()
                .collect(Collectors.toMap(UserNodeProgress::getNodeId, Function.identity()));
        Instant now = Instant.now();

        List<CourseSummaryResponse> result = new ArrayList<>(courses.size());
        for (Course course : courses) {
            List<Unit> units = unitRepository.findAllByCourseIdOrderByOrderIndex(course.getId());
            List<UUID> unitIds = units.stream().map(Unit::getId).toList();
            List<LessonNode> nodes = unitIds.isEmpty()
                    ? List.of()
                    : nodeRepository.findAllByUnitIdInOrderByOrderIndex(unitIds);
            int completed = 0;
            int cracked = 0;
            for (LessonNode node : nodes) {
                UserNodeProgress progress = progressByNode.get(node.getId());
                if (progress != null) {
                    if ("COMPLETED".equals(progress.getStatus())) {
                        completed++;
                    }
                    if (isCracked(progress, now)) {
                        cracked++;
                    }
                }
            }
            result.add(new CourseSummaryResponse(
                    course.getId(),
                    course.getTitle(),
                    course.getCourseCode(),
                    course.getDescription(),
                    course.isPublic(),
                    course.getCreatedAt(),
                    units.size(),
                    nodes.size(),
                    completed,
                    cracked));
        }
        return result;
    }

    @Transactional
    public CourseSummaryResponse createCourse(String email, CreateCourseRequest request) {
        User user = aiSettingsService.findUser(email);
        Course course = new Course();
        course.setOwnerId(user.getId());
        course.setTitle(request.title().trim());
        course.setCourseCode(trimToNull(request.courseCode()));
        course.setDescription(trimToNull(request.description()));
        course.setPublic(false);
        course = courseRepository.save(course);
        return new CourseSummaryResponse(
                course.getId(),
                course.getTitle(),
                course.getCourseCode(),
                course.getDescription(),
                course.isPublic(),
                course.getCreatedAt(),
                0,
                0,
                0,
                0);
    }

    @Transactional
    public CourseSummaryResponse updateCourse(String email, UUID courseId, UpdateCourseRequest request) {
        User user = aiSettingsService.findUser(email);
        Course course = requireOwnedCourse(user.getId(), courseId);
        course.setTitle(request.title().trim());
        course.setCourseCode(trimToNull(request.courseCode()));
        course.setDescription(trimToNull(request.description()));
        courseRepository.save(course);
        return listCourses(email).stream()
                .filter(item -> item.id().equals(courseId))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public void deleteCourse(String email, UUID courseId) {
        User user = aiSettingsService.findUser(email);
        Course course = requireOwnedCourse(user.getId(), courseId);
        courseRepository.delete(course);
    }

    @Transactional(readOnly = true)
    public SkillTreeResponse getSkillTree(String email, UUID courseId) {
        User user = aiSettingsService.findUser(email);
        Course course = requireOwnedCourse(user.getId(), courseId);
        return buildSkillTree(user.getId(), course);
    }

    @Transactional
    public SkillTreeResponse reorderSkillTree(String email, UUID courseId, ReorderSkillTreeRequest request) {
        User user = aiSettingsService.findUser(email);
        Course course = courseRepository.findByIdForUpdate(courseId)
                .filter(item -> item.getOwnerId().equals(user.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course was not found."));

        List<Unit> existingUnits = unitRepository.findAllByCourseIdOrderByOrderIndex(courseId);
        Map<UUID, Unit> unitById = existingUnits.stream()
                .collect(Collectors.toMap(Unit::getId, Function.identity()));
        List<UUID> existingUnitIds = existingUnits.stream().map(Unit::getId).toList();
        List<LessonNode> existingNodes = existingUnitIds.isEmpty()
                ? List.of()
                : nodeRepository.findAllByUnitIdInOrderByOrderIndex(existingUnitIds);
        Map<UUID, LessonNode> nodeById = existingNodes.stream()
                .collect(Collectors.toMap(LessonNode::getId, Function.identity()));

        validateReorderPayload(request, unitById.keySet(), nodeById.keySet());

        // Phase 1: assign temporary negative order_index values to satisfy UNIQUE constraints.
        for (int i = 0; i < existingUnits.size(); i++) {
            existingUnits.get(i).setOrderIndex(-1 - i);
        }
        unitRepository.saveAllAndFlush(existingUnits);

        for (int i = 0; i < existingNodes.size(); i++) {
            existingNodes.get(i).setOrderIndex(-1 - i);
        }
        nodeRepository.saveAllAndFlush(existingNodes);

        // Phase 2: write final positions, boss flags, and sequential prerequisites.
        UUID previousNodeId = null;
        for (int unitIndex = 0; unitIndex < request.units().size(); unitIndex++) {
            UnitOrderItem item = request.units().get(unitIndex);
            Unit unit = unitById.get(item.unitId());
            unit.setOrderIndex(unitIndex);

            List<UUID> nodeIds = item.nodeIds();
            for (int nodeIndex = 0; nodeIndex < nodeIds.size(); nodeIndex++) {
                LessonNode node = nodeById.get(nodeIds.get(nodeIndex));
                node.setUnitId(unit.getId());
                node.setOrderIndex(nodeIndex);
                node.setBossNode(nodeIndex == nodeIds.size() - 1);
                node.setPrerequisiteNodeId(previousNodeId);
                previousNodeId = node.getId();
            }
        }
        unitRepository.saveAllAndFlush(existingUnits);
        nodeRepository.saveAllAndFlush(existingNodes);

        return buildSkillTree(user.getId(), course);
    }

    private SkillTreeResponse buildSkillTree(UUID userId, Course course) {
        List<Unit> units = unitRepository.findAllByCourseIdOrderByOrderIndex(course.getId());
        List<UUID> unitIds = units.stream().map(Unit::getId).toList();
        List<LessonNode> allNodes = unitIds.isEmpty()
                ? List.of()
                : nodeRepository.findAllByUnitIdInOrderByOrderIndex(unitIds);

        Map<UUID, List<LessonNode>> nodesByUnit = allNodes.stream()
                .collect(Collectors.groupingBy(LessonNode::getUnitId));
        List<UUID> nodeIds = allNodes.stream().map(LessonNode::getId).toList();
        Map<UUID, Long> questionCounts = nodeIds.isEmpty()
                ? Map.of()
                : questionRepository.findAllByNodeIdIn(nodeIds).stream()
                        .collect(Collectors.groupingBy(Question::getNodeId, Collectors.counting()));
        Map<UUID, UserNodeProgress> progressByNode = progressRepository.findAllByUserId(userId).stream()
                .collect(Collectors.toMap(UserNodeProgress::getNodeId, Function.identity()));

        Instant now = Instant.now();
        List<UnitTreeDto> unitDtos = new ArrayList<>(units.size());
        for (Unit unit : units) {
            List<LessonNode> unitNodes = nodesByUnit.getOrDefault(unit.getId(), List.of());
            List<LessonNodeTreeDto> nodeDtos = new ArrayList<>(unitNodes.size());
            for (LessonNode node : unitNodes) {
                UserNodeProgress progress = progressByNode.get(node.getId());
                String status = resolveNodeStatus(node, progress, progressByNode);
                boolean cracked = progress != null && isCracked(progress, now);
                nodeDtos.add(new LessonNodeTreeDto(
                        node.getId(),
                        node.getUnitId(),
                        node.getPrerequisiteNodeId(),
                        node.getTitle(),
                        node.getSummaryMarkdown(),
                        node.getOrderIndex(),
                        node.isBossNode(),
                        status,
                        progress == null ? 0 : progress.getMasteryLevel(),
                        cracked,
                        progress == null ? null : progress.getNextReviewAt(),
                        questionCounts.getOrDefault(node.getId(), 0L).intValue()));
            }
            unitDtos.add(new UnitTreeDto(
                    unit.getId(),
                    unit.getTitle(),
                    unit.getDescription(),
                    unit.getOrderIndex(),
                    nodeDtos));
        }

        return new SkillTreeResponse(
                course.getId(),
                course.getTitle(),
                course.getCourseCode(),
                course.getDescription(),
                unitDtos);
    }

    private String resolveNodeStatus(
            LessonNode node,
            UserNodeProgress progress,
            Map<UUID, UserNodeProgress> progressByNode) {
        if (progress != null && "COMPLETED".equals(progress.getStatus())) {
            return "COMPLETED";
        }
        if (node.getPrerequisiteNodeId() == null) {
            return "UNLOCKED";
        }
        UserNodeProgress prerequisite = progressByNode.get(node.getPrerequisiteNodeId());
        if (prerequisite != null && "COMPLETED".equals(prerequisite.getStatus())) {
            return "UNLOCKED";
        }
        // Ignore a stale UNLOCKED status left over from before a reorder;
        // the prerequisite chain is the source of truth.
        return "LOCKED";
    }

    private boolean isCracked(UserNodeProgress progress, Instant now) {
        return "COMPLETED".equals(progress.getStatus())
                && progress.getNextReviewAt() != null
                && progress.getNextReviewAt().isBefore(now);
    }

    private void validateReorderPayload(
            ReorderSkillTreeRequest request,
            Set<UUID> expectedUnitIds,
            Set<UUID> expectedNodeIds) {
        Set<UUID> seenUnits = new HashSet<>();
        Set<UUID> seenNodes = new HashSet<>();
        for (UnitOrderItem item : request.units()) {
            if (!seenUnits.add(item.unitId()) || !expectedUnitIds.contains(item.unitId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reorder payload contains invalid or duplicate unit IDs.");
            }
            for (UUID nodeId : item.nodeIds()) {
                if (!seenNodes.add(nodeId) || !expectedNodeIds.contains(nodeId)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reorder payload contains invalid or duplicate lesson node IDs.");
                }
            }
        }
        if (seenUnits.size() != expectedUnitIds.size() || seenNodes.size() != expectedNodeIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reorder payload must include every unit and lesson node in the course.");
        }
    }

    private Course requireOwnedCourse(UUID ownerId, UUID courseId) {
        return courseRepository.findById(courseId)
                .filter(course -> course.getOwnerId().equals(ownerId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course was not found."));
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
