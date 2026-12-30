package com.duy.edupath.ingestion;

import com.duy.edupath.course.Course;
import com.duy.edupath.course.CourseRepository;
import com.duy.edupath.course.LessonNode;
import com.duy.edupath.course.LessonNodeRepository;
import com.duy.edupath.course.Unit;
import com.duy.edupath.course.UnitRepository;
import com.duy.edupath.learning.Question;
import com.duy.edupath.learning.QuestionOptions;
import com.duy.edupath.learning.QuestionRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IngestionPersistenceService {

    private final DocumentRepository documentRepository;
    private final CourseRepository courseRepository;
    private final UnitRepository unitRepository;
    private final LessonNodeRepository lessonNodeRepository;
    private final QuestionRepository questionRepository;

    public IngestionPersistenceService(
            DocumentRepository documentRepository,
            CourseRepository courseRepository,
            UnitRepository unitRepository,
            LessonNodeRepository lessonNodeRepository,
            QuestionRepository questionRepository) {
        this.documentRepository = documentRepository;
        this.courseRepository = courseRepository;
        this.unitRepository = unitRepository;
        this.lessonNodeRepository = lessonNodeRepository;
        this.questionRepository = questionRepository;
    }

    @Transactional
    public void complete(UUID documentId, List<SkillTreeAiGenerator.GeneratedUnit> generatedUnits) {
        DocumentEntity document = findDocument(documentId);
        IngestionMode mode = IngestionMode.valueOf(document.getIngestionMode());
        Course course = courseRepository.findByIdForUpdate(document.getCourseId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course was not found."));

        if (mode == IngestionMode.APPEND_NEW_UNITS) {
            appendUnits(course, generatedUnits);
        } else {
            mergeIntoUnit(course, document.getTargetUnitId(), generatedUnits);
        }

        document.setParseStatus("COMPLETED");
        document.setErrorMessage(null);
        documentRepository.save(document);
    }

    @Transactional
    public void markProcessing(UUID documentId) {
        DocumentEntity document = findDocument(documentId);
        document.setParseStatus("PROCESSING");
        document.setErrorMessage(null);
        documentRepository.save(document);
    }

    @Transactional
    public void saveExtractedMarkdown(UUID documentId, String markdown) {
        DocumentEntity document = findDocument(documentId);
        document.setExtractedMarkdown(markdown);
        documentRepository.save(document);
    }

    @Transactional
    public void markFailed(UUID documentId, String message) {
        DocumentEntity document = findDocument(documentId);
        document.setParseStatus("FAILED");
        document.setErrorMessage(limitErrorMessage(message));
        documentRepository.save(document);
    }

    @Transactional(readOnly = true)
    public List<LessonNode> findTargetNodes(UUID courseId, UUID targetUnitId) {
        Unit unit = unitRepository.findById(targetUnitId)
                .filter(candidate -> candidate.getCourseId().equals(courseId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target Unit was not found."));
        return lessonNodeRepository.findAllByUnitIdOrderByOrderIndex(unit.getId());
    }

    private void appendUnits(Course course, List<SkillTreeAiGenerator.GeneratedUnit> generatedUnits) {
        List<Unit> currentUnits = unitRepository.findAllByCourseIdOrderByOrderIndex(course.getId());
        int orderIndex = currentUnits.stream().mapToInt(Unit::getOrderIndex).max().orElse(-1) + 1;
        UUID previousNodeId = null;
        for (int index = currentUnits.size() - 1; index >= 0 && previousNodeId == null; index--) {
            List<LessonNode> nodes = lessonNodeRepository.findAllByUnitIdOrderByOrderIndex(currentUnits.get(index).getId());
            if (!nodes.isEmpty()) {
                previousNodeId = nodes.get(nodes.size() - 1).getId();
            }
        }
        for (SkillTreeAiGenerator.GeneratedUnit generated : generatedUnits) {
            validateNodeCount(generated.lessons().size(), 3, 5);
            Unit unit = new Unit();
            unit.setCourseId(course.getId());
            unit.setTitle(generated.title().strip());
            unit.setDescription(blankToNull(generated.description()));
            unit.setOrderIndex(orderIndex++);
            unit = unitRepository.save(unit);
            previousNodeId = persistLessons(unit, generated.lessons(), 0, previousNodeId, true, new HashMap<>());
        }
    }

    private void mergeIntoUnit(
            Course course,
            UUID targetUnitId,
            List<SkillTreeAiGenerator.GeneratedUnit> generatedUnits) {
        if (targetUnitId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "MERGE_INTO_UNIT requires a target Unit.");
        }
        Unit targetUnit = unitRepository.findByIdForUpdate(targetUnitId)
                .filter(unit -> unit.getCourseId().equals(course.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target Unit was not found."));
        List<LessonNode> existingNodes = new ArrayList<>(
                lessonNodeRepository.findAllByUnitIdOrderByOrderIndex(targetUnitId));
        int generatedNodeCount = generatedUnits.stream()
                .mapToInt(unit -> unit.lessons().size())
                .sum();
        int finalNodeCount = existingNodes.size() + generatedNodeCount;
        if (finalNodeCount < 3 || finalNodeCount > 5) {
            throw new IllegalArgumentException("A Unit must contain between 3 and 5 lesson nodes after merging.");
        }

        Map<UUID, UUID> existingNodeIds = new HashMap<>();
        Map<String, UUID> nodeIdsByTitle = new HashMap<>();
        for (LessonNode node : existingNodes) {
            existingNodeIds.put(node.getId(), node.getId());
            nodeIdsByTitle.put(normalizeTitle(node.getTitle()), node.getId());
            if (generatedNodeCount > 0) {
                node.setBossNode(false);
            }
        }
        if (generatedNodeCount > 0) {
            lessonNodeRepository.saveAll(existingNodes);
        }

        int nextPosition = existingNodes.stream().mapToInt(LessonNode::getOrderIndex).max().orElse(-1) + 1;
        UUID oldLastNodeId = existingNodes.isEmpty()
                ? null
                : existingNodes.get(existingNodes.size() - 1).getId();
        // An empty target Unit still sits in the course chain: its first new
        // node must wait for the last node of the preceding Unit.
        UUID chainPredecessorId = oldLastNodeId != null
                ? oldLastNodeId
                : lastNodeIdBeforeUnit(course.getId(), targetUnit);
        UUID previousNodeId = chainPredecessorId;
        for (SkillTreeAiGenerator.GeneratedUnit generated : generatedUnits) {
            previousNodeId = persistLessons(
                    targetUnit,
                    generated.lessons(),
                    nextPosition,
                    previousNodeId,
                    false,
                    nodeIdsByTitle);
            nextPosition += generated.lessons().size();
        }
        if (generatedNodeCount > 0) {
            List<LessonNode> allNodes = lessonNodeRepository.findAllByUnitIdOrderByOrderIndex(targetUnitId);
            LessonNode lastNode = allNodes.get(allNodes.size() - 1);
            lastNode.setBossNode(true);
            lessonNodeRepository.save(lastNode);
            // Keep the sequential chain intact: nodes outside this Unit that
            // waited on the old last node now wait on the new boss node.
            if (chainPredecessorId != null && !chainPredecessorId.equals(lastNode.getId())) {
                List<LessonNode> followers = lessonNodeRepository.findAllByPrerequisiteNodeId(chainPredecessorId)
                        .stream()
                        .filter(node -> !node.getUnitId().equals(targetUnitId))
                        .toList();
                followers.forEach(node -> node.setPrerequisiteNodeId(lastNode.getId()));
                if (!followers.isEmpty()) {
                    lessonNodeRepository.saveAll(followers);
                }
            }
        }

        for (SkillTreeAiGenerator.GeneratedUnit generated : generatedUnits) {
            for (SkillTreeAiGenerator.GeneratedQuestionSet addition : generated.questionAdditions()) {
                UUID nodeId = addition.targetNodeId() != null
                        ? existingNodeIds.get(addition.targetNodeId())
                        : nodeIdsByTitle.get(normalizeTitle(addition.targetNodeTitle()));
                if (nodeId == null) {
                    throw new IllegalArgumentException("Generated questions reference a node outside the target Unit.");
                }
                persistQuestions(nodeId, addition.questions());
            }
        }
    }

    private UUID lastNodeIdBeforeUnit(UUID courseId, Unit targetUnit) {
        List<Unit> units = unitRepository.findAllByCourseIdOrderByOrderIndex(courseId);
        UUID previousNodeId = null;
        for (Unit unit : units) {
            if (unit.getOrderIndex() >= targetUnit.getOrderIndex()) {
                break;
            }
            List<LessonNode> nodes = lessonNodeRepository.findAllByUnitIdOrderByOrderIndex(unit.getId());
            if (!nodes.isEmpty()) {
                previousNodeId = nodes.get(nodes.size() - 1).getId();
            }
        }
        return previousNodeId;
    }

    private UUID persistLessons(
            Unit unit,
            List<SkillTreeAiGenerator.GeneratedLesson> lessons,
            int firstPosition,
            UUID previousNodeId,
            boolean markLastAsBoss,
            Map<String, UUID> nodeIdsByTitle) {
        for (int index = 0; index < lessons.size(); index++) {
            SkillTreeAiGenerator.GeneratedLesson generated = lessons.get(index);
            LessonNode node = new LessonNode();
            node.setUnitId(unit.getId());
            node.setTitle(generated.title().strip());
            node.setSummaryMarkdown(generated.summaryMarkdown().strip());
            node.setOrderIndex(firstPosition + index);
            node.setPrerequisiteNodeId(previousNodeId);
            node.setBossNode(markLastAsBoss && index == lessons.size() - 1);
            node = lessonNodeRepository.save(node);
            nodeIdsByTitle.put(normalizeTitle(node.getTitle()), node.getId());
            persistQuestions(node.getId(), generated.questions());
            previousNodeId = node.getId();
        }
        return previousNodeId;
    }

    private void persistQuestions(UUID nodeId, List<SkillTreeAiGenerator.GeneratedQuestion> generatedQuestions) {
        List<Question> questions = generatedQuestions.stream()
                .map(generated -> {
                    Question question = new Question();
                    question.setNodeId(nodeId);
                    question.setQuestionType(generated.questionType());
                    question.setDifficultyLevel(generated.difficultyLevel());
                    question.setPromptMarkdown(generated.promptMarkdown().strip());
                    question.setOptionsJson(
                            QuestionOptions.sanitize(generated.questionType(), generated.optionsJson()));
                    question.setCorrectAnswer(generated.correctAnswer().strip());
                    question.setExplanationMarkdown(generated.explanationMarkdown().strip());
                    return question;
                })
                .toList();
        questionRepository.saveAll(questions);
    }

    private DocumentEntity findDocument(UUID documentId) {
        return documentRepository.findById(documentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document was not found."));
    }

    private void validateNodeCount(int count, int minimum, int maximum) {
        if (count < minimum || count > maximum) {
            throw new IllegalArgumentException(
                    "Generated Units must contain between " + minimum + " and " + maximum + " lesson nodes.");
        }
    }

    private String normalizeTitle(String title) {
        return title == null ? "" : title.strip().toLowerCase(Locale.ROOT);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String limitErrorMessage(String message) {
        if (message == null || message.isBlank()) {
            return "Document processing failed.";
        }
        return message.length() <= 4_000 ? message : message.substring(0, 4_000);
    }
}
