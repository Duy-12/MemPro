package com.duy.edupath.learning;

import com.duy.edupath.auth.AiSettingsService;
import com.duy.edupath.auth.User;
import com.duy.edupath.auth.UserRepository;
import com.duy.edupath.course.Course;
import com.duy.edupath.course.CourseRepository;
import com.duy.edupath.course.LessonNode;
import com.duy.edupath.course.LessonNodeRepository;
import com.duy.edupath.course.Unit;
import com.duy.edupath.course.UnitRepository;
import com.duy.edupath.learning.LearningDtos.AttemptResponse;
import com.duy.edupath.learning.LearningDtos.CompleteSessionResponse;
import com.duy.edupath.learning.LearningDtos.QuestionDto;
import com.duy.edupath.learning.LearningDtos.StartSessionResponse;
import com.duy.edupath.learning.LearningDtos.SubmitAttemptRequest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LearningService {

    private static final Set<String> FLASHCARD_PASS_TOKENS =
            Set.of("REMEMBERED", "PASS", "YES", "TRUE", "CORRECT", "OK");

    private final LessonNodeRepository nodeRepository;
    private final UnitRepository unitRepository;
    private final CourseRepository courseRepository;
    private final QuestionRepository questionRepository;
    private final LearningSessionRepository sessionRepository;
    private final UserQuestionAttemptRepository attemptRepository;
    private final UserNodeProgressRepository progressRepository;
    private final UserRepository userRepository;
    private final AiSettingsService aiSettingsService;
    private final FeynmanGradingService feynmanGradingService;
    private final Sm2Scheduler sm2Scheduler;

    public LearningService(
            LessonNodeRepository nodeRepository,
            UnitRepository unitRepository,
            CourseRepository courseRepository,
            QuestionRepository questionRepository,
            LearningSessionRepository sessionRepository,
            UserQuestionAttemptRepository attemptRepository,
            UserNodeProgressRepository progressRepository,
            UserRepository userRepository,
            AiSettingsService aiSettingsService,
            FeynmanGradingService feynmanGradingService,
            Sm2Scheduler sm2Scheduler) {
        this.nodeRepository = nodeRepository;
        this.unitRepository = unitRepository;
        this.courseRepository = courseRepository;
        this.questionRepository = questionRepository;
        this.sessionRepository = sessionRepository;
        this.attemptRepository = attemptRepository;
        this.progressRepository = progressRepository;
        this.userRepository = userRepository;
        this.aiSettingsService = aiSettingsService;
        this.feynmanGradingService = feynmanGradingService;
        this.sm2Scheduler = sm2Scheduler;
    }

    @Transactional
    public StartSessionResponse startSession(String email, UUID nodeId) {
        User user = aiSettingsService.findUser(email);
        NodeContext context = requireOwnedNode(user.getId(), nodeId);
        LessonNode node = context.node();

        if (!isNodeUnlocked(user.getId(), node)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Complete the prerequisite lesson node first.");
        }

        List<Question> questions = orderedQuestions(nodeId);
        if (questions.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This lesson node has no questions yet.");
        }

        // Reuse the in-progress session so restarting cannot reset hearts mid-attempt.
        for (LearningSession existing
                : sessionRepository.findAllByUserIdAndNodeIdOrderByStartedAtDesc(user.getId(), nodeId)) {
            if ("ACTIVE".equals(existing.getStatus())) {
                return toStartResponse(existing, context, questions);
            }
        }

        LearningSession session = new LearningSession();
        session.setUserId(user.getId());
        session.setNodeId(nodeId);
        session.setHeartsRemaining(5);
        session.setXpEarned(0);
        session.setStatus("ACTIVE");
        session = sessionRepository.save(session);

        return toStartResponse(session, context, questions);
    }

    @Transactional(readOnly = true)
    public StartSessionResponse getSession(String email, UUID sessionId) {
        User user = aiSettingsService.findUser(email);
        LearningSession session = requireOwnedSession(user.getId(), sessionId);
        NodeContext context = requireOwnedNode(user.getId(), session.getNodeId());
        return toStartResponse(session, context, orderedQuestions(session.getNodeId()));
    }

    @Transactional
    public AttemptResponse submitAttempt(String email, UUID sessionId, SubmitAttemptRequest request) {
        User user = aiSettingsService.findUser(email);
        LearningSession session = requireOwnedSession(user.getId(), sessionId);
        if (!"ACTIVE".equals(session.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Learning session is no longer active.");
        }

        NodeContext context = requireOwnedNode(user.getId(), session.getNodeId());
        Question question = questionRepository.findById(request.questionId())
                .filter(q -> q.getNodeId().equals(session.getNodeId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question was not found in this session."));

        boolean alreadyPassedQuestion = attemptRepository.findAllBySessionIdOrderByAttemptedAt(sessionId).stream()
                .anyMatch(attempt -> attempt.getQuestionId().equals(question.getId()) && attempt.isPassed());

        boolean isPassed;
        String aiCorrect = null;
        String aiMissing = null;
        String responseText = request.userResponse().trim();

        switch (question.getQuestionType()) {
            case "MCQ" -> isPassed = normalize(responseText).equals(normalize(question.getCorrectAnswer()));
            case "CLOZE" -> isPassed = normalize(responseText).equals(normalize(question.getCorrectAnswer()));
            case "FLASHCARD" -> isPassed = FLASHCARD_PASS_TOKENS.contains(responseText.toUpperCase(Locale.ROOT));
            case "FEYNMAN_SHORT" -> {
                FeynmanGradingService.FeynmanResult graded = feynmanGradingService.grade(
                        user,
                        question.getPromptMarkdown(),
                        question.getCorrectAnswer(),
                        responseText);
                isPassed = graded.isPassed();
                aiCorrect = graded.aiFeedbackCorrect();
                aiMissing = graded.aiFeedbackMissing();
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported question type.");
        }

        UserQuestionAttempt attempt = new UserQuestionAttempt();
        attempt.setSessionId(sessionId);
        attempt.setQuestionId(question.getId());
        attempt.setUserResponse(responseText);
        attempt.setPassed(isPassed);
        attempt.setAiFeedbackCorrect(aiCorrect);
        attempt.setAiFeedbackMissing(aiMissing);
        attempt = attemptRepository.save(attempt);

        String summaryToReturn = null;
        if (isPassed) {
            if (!alreadyPassedQuestion) {
                session.setXpEarned(session.getXpEarned() + (10 * question.getDifficultyLevel()));
            }
        } else if (!alreadyPassedQuestion) {
            // A wrong retry of an already-passed question costs no heart and
            // does not revoke the earlier pass in this session.
            int remaining = Math.max(0, session.getHeartsRemaining() - 1);
            session.setHeartsRemaining(remaining);
            if (remaining == 0) {
                session.setStatus("FAILED_OUT_OF_HEARTS");
                session.setCompletedAt(Instant.now());
                summaryToReturn = context.node().getSummaryMarkdown();
            }
        }
        sessionRepository.save(session);

        return new AttemptResponse(
                attempt.getId(),
                question.getId(),
                isPassed,
                session.getHeartsRemaining(),
                session.getXpEarned(),
                session.getStatus(),
                question.getCorrectAnswer(),
                question.getExplanationMarkdown(),
                aiCorrect,
                aiMissing,
                summaryToReturn);
    }

    @Transactional
    public CompleteSessionResponse completeSession(String email, UUID sessionId) {
        User user = aiSettingsService.findUser(email);
        LearningSession session = requireOwnedSession(user.getId(), sessionId);
        NodeContext context = requireOwnedNode(user.getId(), session.getNodeId());
        LessonNode node = context.node();

        if ("FAILED_OUT_OF_HEARTS".equals(session.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Session failed out of hearts. Review the summary and start a new attempt.");
        }

        Instant now = Instant.now();
        UserNodeProgress progress = progressRepository.findByUserIdAndNodeId(user.getId(), node.getId())
                .orElseGet(() -> {
                    UserNodeProgress created = new UserNodeProgress();
                    created.setUserId(user.getId());
                    created.setNodeId(node.getId());
                    return created;
                });

        if ("COMPLETED".equals(session.getStatus())) {
            return new CompleteSessionResponse(
                    session.getId(),
                    session.getStatus(),
                    session.getXpEarned(),
                    user.getTotalXp(),
                    user.getCurrentStreak(),
                    session.getHeartsRemaining(),
                    progress.getMasteryLevel(),
                    progress.getNextReviewAt(),
                    null);
        }

        List<Question> questions = questionRepository.findAllByNodeId(node.getId());
        List<UserQuestionAttempt> attempts = attemptRepository.findAllBySessionIdOrderByAttemptedAt(sessionId);
        Set<UUID> passedIds = attempts.stream()
                .filter(UserQuestionAttempt::isPassed)
                .map(UserQuestionAttempt::getQuestionId)
                .collect(Collectors.toSet());
        boolean allPassed = !questions.isEmpty()
                && questions.stream().allMatch(question -> passedIds.contains(question.getId()));
        if (!allPassed) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pass every question in this lesson node before completing the session.");
        }

        boolean firstCompletion = !"COMPLETED".equals(progress.getStatus());
        // Boss bonus is a one-time reward for first clearing the boss node.
        int bossBonus = node.isBossNode() && firstCompletion ? 20 : 0;
        int totalSessionXp = session.getXpEarned() + bossBonus;
        session.setXpEarned(totalSessionXp);
        session.setStatus("COMPLETED");
        session.setCompletedAt(now);
        sessionRepository.save(session);

        // Reschedule SM-2 only on first completion or when a review is due
        // (cracked node); early repeats must not inflate the interval.
        boolean reviewDue = progress.getNextReviewAt() == null || !progress.getNextReviewAt().isAfter(now);
        if (firstCompletion || reviewDue) {
            int quality = session.getHeartsRemaining() == 5 ? 5 : session.getHeartsRemaining() >= 3 ? 4 : 3;
            Sm2Scheduler.Sm2Result sm2 = sm2Scheduler.schedule(
                    progress.getEaseFactor(),
                    progress.getIntervalDays(),
                    progress.getRepetitions(),
                    quality,
                    now);
            progress.setEaseFactor(sm2.easeFactor());
            progress.setIntervalDays(sm2.intervalDays());
            progress.setRepetitions(sm2.repetitions());
            progress.setMasteryLevel(sm2.masteryLevel());
            progress.setNextReviewAt(sm2.nextReviewAt());
        }
        progress.setStatus("COMPLETED");
        progressRepository.save(progress);

        UUID unlockedNodeId = null;
        for (LessonNode next : nodeRepository.findAllByPrerequisiteNodeId(node.getId())) {
            UserNodeProgress nextProgress = progressRepository.findByUserIdAndNodeId(user.getId(), next.getId())
                    .orElseGet(() -> {
                        UserNodeProgress created = new UserNodeProgress();
                        created.setUserId(user.getId());
                        created.setNodeId(next.getId());
                        return created;
                    });
            if (!"COMPLETED".equals(nextProgress.getStatus())) {
                nextProgress.setStatus("UNLOCKED");
                progressRepository.save(nextProgress);
                if (unlockedNodeId == null) {
                    unlockedNodeId = next.getId();
                }
            }
        }

        user.setTotalXp(user.getTotalXp() + totalSessionXp);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate lastDate = user.getLastStudyDate();
        if (lastDate == null || lastDate.isBefore(today.minusDays(1))) {
            user.setCurrentStreak(1);
        } else if (lastDate.equals(today.minusDays(1))) {
            user.setCurrentStreak(user.getCurrentStreak() + 1);
        }
        user.setLastStudyDate(today);
        userRepository.save(user);

        return new CompleteSessionResponse(
                session.getId(),
                session.getStatus(),
                totalSessionXp,
                user.getTotalXp(),
                user.getCurrentStreak(),
                session.getHeartsRemaining(),
                progress.getMasteryLevel(),
                progress.getNextReviewAt(),
                unlockedNodeId);
    }

    private List<Question> orderedQuestions(UUID nodeId) {
        return questionRepository.findAllByNodeId(nodeId).stream()
                .sorted(Comparator.comparingInt(Question::getDifficultyLevel)
                        .thenComparing(Question::getQuestionType))
                .toList();
    }

    private StartSessionResponse toStartResponse(LearningSession session, NodeContext context, List<Question> questions) {
        List<QuestionDto> questionDtos = questions.stream()
                .map(q -> new QuestionDto(
                        q.getId(),
                        q.getQuestionType(),
                        q.getDifficultyLevel(),
                        q.getPromptMarkdown(),
                        QuestionOptions.sanitize(q.getQuestionType(), q.getOptionsJson()),
                        "FLASHCARD".equals(q.getQuestionType()) ? q.getCorrectAnswer() : null))
                .toList();
        return new StartSessionResponse(
                session.getId(),
                context.node().getId(),
                context.course().getId(),
                context.node().getTitle(),
                context.node().getSummaryMarkdown(),
                context.node().isBossNode(),
                session.getHeartsRemaining(),
                session.getXpEarned(),
                session.getStatus(),
                questionDtos);
    }

    private boolean isNodeUnlocked(UUID userId, LessonNode node) {
        UserNodeProgress progress = progressRepository.findByUserIdAndNodeId(userId, node.getId()).orElse(null);
        if (progress != null && "COMPLETED".equals(progress.getStatus())) {
            return true;
        }
        // A stale UNLOCKED status (e.g. after a skill-tree reorder moved this
        // node behind an unfinished prerequisite) must not bypass the chain.
        if (node.getPrerequisiteNodeId() == null) {
            return true;
        }
        UserNodeProgress prerequisite = progressRepository.findByUserIdAndNodeId(userId, node.getPrerequisiteNodeId())
                .orElse(null);
        return prerequisite != null && "COMPLETED".equals(prerequisite.getStatus());
    }

    private NodeContext requireOwnedNode(UUID userId, UUID nodeId) {
        LessonNode node = nodeRepository.findById(nodeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson node was not found."));
        Unit unit = unitRepository.findById(node.getUnitId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unit was not found."));
        Course course = courseRepository.findById(unit.getCourseId())
                .filter(item -> item.getOwnerId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson node was not found."));
        return new NodeContext(node, course);
    }

    private LearningSession requireOwnedSession(UUID userId, UUID sessionId) {
        return sessionRepository.findById(sessionId)
                .filter(session -> session.getUserId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Learning session was not found."));
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private record NodeContext(LessonNode node, Course course) {
    }
}
