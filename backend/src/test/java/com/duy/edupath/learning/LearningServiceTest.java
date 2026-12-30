package com.duy.edupath.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duy.edupath.auth.AiSettingsService;
import com.duy.edupath.auth.User;
import com.duy.edupath.auth.UserRepository;
import com.duy.edupath.course.Course;
import com.duy.edupath.course.CourseRepository;
import com.duy.edupath.course.LessonNode;
import com.duy.edupath.course.LessonNodeRepository;
import com.duy.edupath.course.Unit;
import com.duy.edupath.course.UnitRepository;
import com.duy.edupath.learning.LearningDtos.SubmitAttemptRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class LearningServiceTest {

    private static final String EMAIL = "student@example.com";

    private LessonNodeRepository nodeRepository;
    private UnitRepository unitRepository;
    private CourseRepository courseRepository;
    private QuestionRepository questionRepository;
    private LearningSessionRepository sessionRepository;
    private UserQuestionAttemptRepository attemptRepository;
    private UserNodeProgressRepository progressRepository;
    private UserRepository userRepository;
    private AiSettingsService aiSettingsService;
    private FeynmanGradingService feynmanGradingService;
    private LearningService service;

    private User user;
    private Course course;
    private Unit unit;
    private LessonNode node;
    private Question mcq;
    private Question cloze;
    private Question feynman;
    private List<Question> questions;
    private List<UserQuestionAttempt> attempts;
    private Map<UUID, UserNodeProgress> progressByNode;

    @BeforeEach
    void setUp() {
        nodeRepository = mock(LessonNodeRepository.class);
        unitRepository = mock(UnitRepository.class);
        courseRepository = mock(CourseRepository.class);
        questionRepository = mock(QuestionRepository.class);
        sessionRepository = mock(LearningSessionRepository.class);
        attemptRepository = mock(UserQuestionAttemptRepository.class);
        progressRepository = mock(UserNodeProgressRepository.class);
        userRepository = mock(UserRepository.class);
        aiSettingsService = mock(AiSettingsService.class);
        feynmanGradingService = mock(FeynmanGradingService.class);
        service = new LearningService(
                nodeRepository, unitRepository, courseRepository, questionRepository,
                sessionRepository, attemptRepository, progressRepository, userRepository,
                aiSettingsService, feynmanGradingService, new Sm2Scheduler());

        user = new User(EMAIL, "hash", "Student");
        user.setId(UUID.randomUUID());
        course = new Course();
        course.setId(UUID.randomUUID());
        course.setOwnerId(user.getId());
        course.setTitle("Course");
        unit = new Unit();
        unit.setId(UUID.randomUUID());
        unit.setCourseId(course.getId());
        unit.setTitle("Unit 1");
        node = node(unit.getId(), "Node 1", true, null);

        mcq = question(node.getId(), "MCQ", 1, "4");
        cloze = question(node.getId(), "CLOZE", 2, "Paris");
        feynman = question(node.getId(), "FEYNMAN_SHORT", 3, "Reference explanation");
        questions = new ArrayList<>(List.of(mcq, cloze, feynman));
        attempts = new ArrayList<>();
        progressByNode = new HashMap<>();

        when(aiSettingsService.findUser(EMAIL)).thenReturn(user);
        when(nodeRepository.findById(node.getId())).thenReturn(Optional.of(node));
        when(unitRepository.findById(unit.getId())).thenReturn(Optional.of(unit));
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        when(questionRepository.findAllByNodeId(node.getId())).thenAnswer(call -> List.copyOf(questions));
        when(questionRepository.findById(any(UUID.class))).thenAnswer(call -> {
            UUID id = call.getArgument(0);
            return questions.stream().filter(q -> q.getId().equals(id)).findFirst();
        });
        when(sessionRepository.findAllByUserIdAndNodeIdOrderByStartedAtDesc(user.getId(), node.getId()))
                .thenReturn(List.of());
        when(sessionRepository.save(any(LearningSession.class))).thenAnswer(call -> {
            LearningSession session = call.getArgument(0);
            if (session.getId() == null) {
                session.setId(UUID.randomUUID());
            }
            return session;
        });
        when(attemptRepository.findAllBySessionIdOrderByAttemptedAt(any(UUID.class)))
                .thenAnswer(call -> attempts.stream()
                        .filter(attempt -> attempt.getSessionId().equals(call.getArgument(0)))
                        .toList());
        when(attemptRepository.save(any(UserQuestionAttempt.class))).thenAnswer(call -> {
            UserQuestionAttempt attempt = call.getArgument(0);
            if (attempt.getId() == null) {
                attempt.setId(UUID.randomUUID());
            }
            attempts.add(attempt);
            return attempt;
        });
        when(progressRepository.findByUserIdAndNodeId(any(UUID.class), any(UUID.class)))
                .thenAnswer(call -> Optional.ofNullable(progressByNode.get(call.getArgument(1))));
        when(progressRepository.save(any(UserNodeProgress.class))).thenAnswer(call -> {
            UserNodeProgress progress = call.getArgument(0);
            if (progress.getId() == null) {
                progress.setId(UUID.randomUUID());
            }
            progressByNode.put(progress.getNodeId(), progress);
            return progress;
        });
        when(nodeRepository.findAllByPrerequisiteNodeId(node.getId())).thenReturn(List.of());
        when(feynmanGradingService.grade(any(), any(), any(), any()))
                .thenReturn(new FeynmanGradingService.FeynmanResult(90, true, "correct part", "missing part"));
    }

    private LessonNode node(UUID unitId, String title, boolean boss, UUID prerequisiteId) {
        LessonNode created = new LessonNode();
        created.setId(UUID.randomUUID());
        created.setUnitId(unitId);
        created.setTitle(title);
        created.setSummaryMarkdown("Summary of " + title);
        created.setBossNode(boss);
        created.setPrerequisiteNodeId(prerequisiteId);
        return created;
    }

    private Question question(UUID nodeId, String type, int difficulty, String correctAnswer) {
        Question created = new Question();
        created.setId(UUID.randomUUID());
        created.setNodeId(nodeId);
        created.setQuestionType(type);
        created.setDifficultyLevel(difficulty);
        created.setPromptMarkdown("Prompt " + type);
        created.setCorrectAnswer(correctAnswer);
        created.setExplanationMarkdown("Explanation");
        return created;
    }

    private LearningSession activeSession(int hearts) {
        LearningSession session = new LearningSession();
        session.setId(UUID.randomUUID());
        session.setUserId(user.getId());
        session.setNodeId(node.getId());
        session.setHeartsRemaining(hearts);
        session.setStatus("ACTIVE");
        when(sessionRepository.findById(session.getId())).thenReturn(Optional.of(session));
        return session;
    }

    private UserNodeProgress progress(UUID nodeId, String status) {
        UserNodeProgress progress = new UserNodeProgress();
        progress.setId(UUID.randomUUID());
        progress.setUserId(user.getId());
        progress.setNodeId(nodeId);
        progress.setStatus(status);
        progressByNode.put(nodeId, progress);
        return progress;
    }

    private void passAll(LearningSession session) {
        service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(mcq.getId(), " 4 "));
        service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(cloze.getId(), "paris"));
        service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(feynman.getId(), "my explanation"));
    }

    @Test
    void startSessionCreatesFiveHeartsAndHidesNonFlashcardAnswers() {
        var response = service.startSession(EMAIL, node.getId());

        assertThat(response.heartsRemaining()).isEqualTo(5);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.isBossNode()).isTrue();
        assertThat(response.questions()).hasSize(3);
        assertThat(response.questions()).allSatisfy(q -> assertThat(q.flashcardBack()).isNull());
    }

    @Test
    void startSessionStripsLeakedAnswerKeysFromOptionsJson() {
        mcq.setOptionsJson(Map.of(
                "choices", List.of("3", "4", "5", "6"),
                "correctAnswer", "4"));
        cloze.setOptionsJson(Map.of("correctAnswer", "Paris"));

        var response = service.startSession(EMAIL, node.getId());

        // Questions are ordered by difficulty: MCQ (1), CLOZE (2), FEYNMAN (3).
        assertThat(response.questions().get(0).optionsJson())
                .containsOnlyKeys("choices")
                .containsEntry("choices", List.of("3", "4", "5", "6"));
        assertThat(response.questions().get(1).optionsJson()).isNull();
        assertThat(response.questions().get(2).optionsJson()).isNull();
    }

    @Test
    void startSessionRejectsNodeOwnedByAnotherUser() {
        course.setOwnerId(UUID.randomUUID());

        assertThatThrownBy(() -> service.startSession(EMAIL, node.getId()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
    }

    @Test
    void startSessionRejectsLockedNodeUntilPrerequisiteCompleted() {
        UUID prerequisiteId = UUID.randomUUID();
        node.setPrerequisiteNodeId(prerequisiteId);

        assertThatThrownBy(() -> service.startSession(EMAIL, node.getId()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");

        progress(prerequisiteId, "COMPLETED");
        assertThat(service.startSession(EMAIL, node.getId()).status()).isEqualTo("ACTIVE");
    }

    @Test
    void staleUnlockedProgressDoesNotBypassPrerequisite() {
        node.setPrerequisiteNodeId(UUID.randomUUID());
        progress(node.getId(), "UNLOCKED");

        assertThatThrownBy(() -> service.startSession(EMAIL, node.getId()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
    }

    @Test
    void startSessionReusesActiveSessionInsteadOfResettingHearts() {
        LearningSession existing = activeSession(2);
        when(sessionRepository.findAllByUserIdAndNodeIdOrderByStartedAtDesc(user.getId(), node.getId()))
                .thenReturn(List.of(existing));

        var response = service.startSession(EMAIL, node.getId());

        assertThat(response.sessionId()).isEqualTo(existing.getId());
        assertThat(response.heartsRemaining()).isEqualTo(2);
        verify(sessionRepository, never()).save(any(LearningSession.class));
    }

    @Test
    void wrongAnswersDeductHeartsAndFifthFailureReturnsSummary() {
        LearningSession session = activeSession(5);

        for (int i = 1; i <= 4; i++) {
            var response = service.submitAttempt(
                    EMAIL, session.getId(), new SubmitAttemptRequest(mcq.getId(), "wrong"));
            assertThat(response.isPassed()).isFalse();
            assertThat(response.heartsRemaining()).isEqualTo(5 - i);
            assertThat(response.summaryMarkdown()).isNull();
        }
        var last = service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(mcq.getId(), "wrong"));

        assertThat(last.heartsRemaining()).isZero();
        assertThat(last.sessionStatus()).isEqualTo("FAILED_OUT_OF_HEARTS");
        assertThat(last.summaryMarkdown()).isEqualTo(node.getSummaryMarkdown());
        assertThatThrownBy(() -> service.submitAttempt(
                EMAIL, session.getId(), new SubmitAttemptRequest(mcq.getId(), "4")))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.completeSession(EMAIL, session.getId()))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void wrongRetryOfPassedQuestionCostsNoHeartAndKeepsPass() {
        LearningSession session = activeSession(5);
        service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(mcq.getId(), "4"));

        var retry = service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(mcq.getId(), "wrong"));

        assertThat(retry.isPassed()).isFalse();
        assertThat(retry.heartsRemaining()).isEqualTo(5);
        service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(cloze.getId(), "Paris"));
        service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(feynman.getId(), "explained"));
        assertThat(service.completeSession(EMAIL, session.getId()).sessionStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void completeSessionRequiresEveryQuestionPassed() {
        LearningSession session = activeSession(5);
        service.submitAttempt(EMAIL, session.getId(), new SubmitAttemptRequest(mcq.getId(), "4"));

        assertThatThrownBy(() -> service.completeSession(EMAIL, session.getId()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
        assertThat(session.getStatus()).isEqualTo("ACTIVE");
        assertThat(user.getTotalXp()).isZero();
        assertThat(progressByNode).doesNotContainKey(node.getId());
    }

    @Test
    void completeSessionAwardsXpBossBonusSm2AndUnlocksNextNode() {
        LessonNode next = node(unit.getId(), "Node 2", false, node.getId());
        when(nodeRepository.findAllByPrerequisiteNodeId(node.getId())).thenReturn(List.of(next));
        LearningSession session = activeSession(5);
        Instant before = Instant.now();
        passAll(session);

        var response = service.completeSession(EMAIL, session.getId());

        // 10*1 + 10*2 + 10*3 question XP + 20 boss bonus.
        assertThat(response.xpEarned()).isEqualTo(80);
        assertThat(response.totalXp()).isEqualTo(80);
        assertThat(response.currentStreak()).isEqualTo(1);
        assertThat(response.unlockedNodeId()).isEqualTo(next.getId());
        UserNodeProgress progress = progressByNode.get(node.getId());
        assertThat(progress.getStatus()).isEqualTo("COMPLETED");
        assertThat(progress.getIntervalDays()).isEqualTo(1);
        assertThat(progress.getRepetitions()).isEqualTo(1);
        assertThat(progress.getMasteryLevel()).isEqualTo(1);
        assertThat(progress.getNextReviewAt())
                .isBetween(before.plus(Duration.ofDays(1)).minusSeconds(5),
                        Instant.now().plus(Duration.ofDays(1)).plusSeconds(5));
        assertThat(progressByNode.get(next.getId()).getStatus()).isEqualTo("UNLOCKED");
    }

    @Test
    void completeSessionIsIdempotent() {
        LearningSession session = activeSession(5);
        passAll(session);
        service.completeSession(EMAIL, session.getId());

        var again = service.completeSession(EMAIL, session.getId());

        assertThat(again.xpEarned()).isEqualTo(80);
        assertThat(user.getTotalXp()).isEqualTo(80);
    }

    @Test
    void repeatCompletionBeforeReviewDueGetsNoBossBonusAndKeepsSm2() {
        UserNodeProgress progress = progress(node.getId(), "COMPLETED");
        progress.setEaseFactor(2.6);
        progress.setIntervalDays(6);
        progress.setRepetitions(2);
        progress.setMasteryLevel(2);
        Instant nextReview = Instant.now().plus(Duration.ofDays(3));
        progress.setNextReviewAt(nextReview);
        LearningSession session = activeSession(5);
        passAll(session);

        var response = service.completeSession(EMAIL, session.getId());

        assertThat(response.xpEarned()).isEqualTo(60);
        assertThat(progress.getIntervalDays()).isEqualTo(6);
        assertThat(progress.getRepetitions()).isEqualTo(2);
        assertThat(progress.getNextReviewAt()).isEqualTo(nextReview);
    }

    @Test
    void crackedReviewCompletionReschedulesSm2() {
        UserNodeProgress progress = progress(node.getId(), "COMPLETED");
        progress.setIntervalDays(1);
        progress.setRepetitions(1);
        progress.setMasteryLevel(1);
        progress.setNextReviewAt(Instant.now().minus(Duration.ofDays(1)));
        LearningSession session = activeSession(4);
        passAll(session);

        service.completeSession(EMAIL, session.getId());

        assertThat(progress.getRepetitions()).isEqualTo(2);
        assertThat(progress.getIntervalDays()).isEqualTo(6);
        assertThat(progress.getNextReviewAt()).isAfter(Instant.now().plus(Duration.ofDays(5)));
    }

    @Test
    void feynmanAttemptReturnsSplitFeedback() {
        LearningSession session = activeSession(5);

        var passed = service.submitAttempt(
                EMAIL, session.getId(), new SubmitAttemptRequest(feynman.getId(), "explained"));
        assertThat(passed.isPassed()).isTrue();
        assertThat(passed.aiFeedbackCorrect()).isEqualTo("correct part");
        assertThat(passed.aiFeedbackMissing()).isEqualTo("missing part");
        assertThat(passed.xpEarned()).isEqualTo(30);

        when(feynmanGradingService.grade(any(), any(), any(), any()))
                .thenReturn(new FeynmanGradingService.FeynmanResult(74, false, "some correct", "key missing"));
        LearningSession second = activeSession(5);
        var failed = service.submitAttempt(
                EMAIL, second.getId(), new SubmitAttemptRequest(feynman.getId(), "weak"));
        assertThat(failed.isPassed()).isFalse();
        assertThat(failed.heartsRemaining()).isEqualTo(4);
        assertThat(failed.aiFeedbackCorrect()).isEqualTo("some correct");
        assertThat(failed.aiFeedbackMissing()).isEqualTo("key missing");
    }

    @Test
    void flashcardSelfAssessmentPassTokens() {
        Question flashcard = question(node.getId(), "FLASHCARD", 1, "Back of card");
        questions = new ArrayList<>(List.of(flashcard));
        when(questionRepository.findById(flashcard.getId())).thenReturn(Optional.of(flashcard));
        LearningSession session = activeSession(5);

        var response = service.submitAttempt(
                EMAIL, session.getId(), new SubmitAttemptRequest(flashcard.getId(), "remembered"));

        assertThat(response.isPassed()).isTrue();
        assertThat(service.startSession(EMAIL, node.getId()).questions().get(0).flashcardBack())
                .isEqualTo("Back of card");
    }

    @Test
    void submitAttemptRejectsOtherUsersSessionAndForeignQuestion() {
        LearningSession session = activeSession(5);
        session.setUserId(UUID.randomUUID());
        assertThatThrownBy(() -> service.submitAttempt(
                EMAIL, session.getId(), new SubmitAttemptRequest(mcq.getId(), "4")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");

        LearningSession own = activeSession(5);
        Question foreign = question(UUID.randomUUID(), "MCQ", 1, "4");
        when(questionRepository.findById(foreign.getId())).thenReturn(Optional.of(foreign));
        assertThatThrownBy(() -> service.submitAttempt(
                EMAIL, own.getId(), new SubmitAttemptRequest(foreign.getId(), "4")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
    }
}
