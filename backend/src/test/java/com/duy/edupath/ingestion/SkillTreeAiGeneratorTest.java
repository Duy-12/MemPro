package com.duy.edupath.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.duy.edupath.auth.User;
import com.duy.edupath.config.DynamicAiClientFactory;
import com.duy.edupath.course.LessonNode;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
import org.junit.jupiter.api.Test;

class SkillTreeAiGeneratorTest {

    @Test
    void splitsLongMarkdownIntoBoundedNonEmptyChunks() {
        String markdown = "first paragraph with content\n\nsecond paragraph with more content";

        List<String> chunks = SkillTreeAiGenerator.splitIntoChunks(markdown, 20);

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk).isNotBlank();
            assertThat(chunk.length()).isLessThanOrEqualTo(20);
        });
        assertThat(String.join("", chunks).replaceAll("\\s", ""))
                .isEqualTo(markdown.replaceAll("\\s", ""));
    }

    @Test
    void rejectsNonPositiveChunkSize() {
        assertThatThrownBy(() -> SkillTreeAiGenerator.splitIntoChunks("content", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsChunkSizeThatCannotFitASurrogatePair() {
        assertThatThrownBy(() -> SkillTreeAiGenerator.splitIntoChunks("\uD83D\uDE00x", 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(SkillTreeAiGenerator.splitIntoChunks("\uD83D\uDE00x", 2))
                .containsExactly("\uD83D\uDE00", "x");
    }

    @Test
    void generatesValidatedAppendUnitFromStructuredModelResponse() throws Exception {
        var lessons = java.util.stream.IntStream.range(0, 3)
                .mapToObj(index -> new SkillTreeAiGenerator.GeneratedLesson("Lesson " + index, "Summary", questions()))
                .toList();
        var draft = new SkillTreeAiGenerator.GeneratedUnit("Unit", "Description", lessons, List.of());
        var result = generatorReturning(draft).generate("Source", student(), IngestionMode.APPEND_NEW_UNITS,
                null, List.of(), ignored -> { });
        assertThat(result).containsExactly(draft);
    }

    @Test
    void mergeIntoFullUnitAddsQuestionsToExistingNodes() throws Exception {
        List<LessonNode> nodes = java.util.stream.IntStream.range(0, 5).mapToObj(index -> {
            LessonNode node = new LessonNode();
            node.setId(UUID.randomUUID());
            node.setTitle("Lesson " + index);
            return node;
        }).toList();
        var addition = new SkillTreeAiGenerator.GeneratedQuestionSet(nodes.get(0).getId(), null, questions());
        var draft = new SkillTreeAiGenerator.GeneratedUnit("Unit", null, List.of(), List.of(addition));
        assertThat(generatorReturning(draft).generate("Source", student(), IngestionMode.MERGE_INTO_UNIT,
                UUID.randomUUID(), nodes, ignored -> { })).containsExactly(draft);
    }

    @Test
    void retriesMergeWhenModelExceedsRemainingNodeCapacity() throws Exception {
        List<LessonNode> existingNodes = java.util.stream.IntStream.range(0, 3).mapToObj(index -> {
            LessonNode node = new LessonNode();
            node.setId(UUID.randomUUID());
            node.setTitle("Existing lesson " + index);
            return node;
        }).toList();
        var oversizedDraft = new SkillTreeAiGenerator.GeneratedUnit(
                "Unit",
                null,
                java.util.stream.IntStream.range(0, 3)
                        .mapToObj(index -> new SkillTreeAiGenerator.GeneratedLesson(
                                "Generated lesson " + index, "Summary", questions()))
                        .toList(),
                List.of());
        var validDraft = new SkillTreeAiGenerator.GeneratedUnit(
                "Unit",
                null,
                java.util.stream.IntStream.range(0, 2)
                        .mapToObj(index -> new SkillTreeAiGenerator.GeneratedLesson(
                                "New lesson " + index, "Summary", questions()))
                        .toList(),
                List.of());
        DynamicAiClientFactory factory = mock(DynamicAiClientFactory.class);
        ChatModel model = mock(ChatModel.class);
        when(factory.getIngestionClient(any(User.class))).thenReturn(model);
        when(model.call(any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(chatResponse(oversizedDraft), chatResponse(validDraft));

        var generated = new SkillTreeAiGenerator(factory).generate(
                "Source",
                student(),
                IngestionMode.MERGE_INTO_UNIT,
                UUID.randomUUID(),
                existingNodes,
                ignored -> { });

        assertThat(generated).containsExactly(validDraft);
        verify(model, times(2)).call(any(org.springframework.ai.chat.prompt.Prompt.class));
    }

    @Test
    void rejectsDuplicateMcqChoicesFromModel() throws Exception {
        var invalidQuestions = new java.util.ArrayList<>(questions());
        invalidQuestions.set(1, new SkillTreeAiGenerator.GeneratedQuestion("MCQ", 2, "Prompt",
                Map.of("choices", List.of("A", "A", "C", "D")), "A", "Explanation"));
        var lessons = java.util.stream.IntStream.range(0, 3)
                .mapToObj(index -> new SkillTreeAiGenerator.GeneratedLesson("Lesson " + index, "Summary", invalidQuestions))
                .toList();
        var generator = generatorReturning(new SkillTreeAiGenerator.GeneratedUnit("Unit", null, lessons, List.of()));
        assertThatThrownBy(() -> generator.generate("Source", student(), IngestionMode.APPEND_NEW_UNITS,
                null, List.of(), ignored -> { })).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("distinct");
    }

    @Test
    void rejectsMcqWhoseCorrectAnswerIsNotOneOfTheChoices() throws Exception {
        var invalidQuestions = new java.util.ArrayList<>(questions());
        invalidQuestions.set(1, new SkillTreeAiGenerator.GeneratedQuestion("MCQ", 2, "Capital of France?",
                Map.of("choices", List.of("Paris", "London", "Rome", "Berlin")), "Madrid", "Explanation"));
        var lessons = java.util.stream.IntStream.range(0, 3)
                .mapToObj(index -> new SkillTreeAiGenerator.GeneratedLesson("Lesson " + index, "Summary", invalidQuestions))
                .toList();
        var generator = generatorReturning(new SkillTreeAiGenerator.GeneratedUnit("Unit", null, lessons, List.of()));
        assertThatThrownBy(() -> generator.generate("Source", student(), IngestionMode.APPEND_NEW_UNITS,
                null, List.of(), ignored -> { })).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("correctAnswer must match one of the four choices");
    }

    @Test
    void normalizesMcqCorrectAnswerToExactChoiceAndStripsExtraOptionsKeys() throws Exception {
        var draftQuestions = new java.util.ArrayList<>(questions());
        draftQuestions.set(0, new SkillTreeAiGenerator.GeneratedQuestion("FLASHCARD", 1, "Prompt",
                Map.of("correctAnswer", "Answer"), "Answer", "Explanation"));
        draftQuestions.set(1, new SkillTreeAiGenerator.GeneratedQuestion("MCQ", 2, "Capital of France?",
                Map.of("choices", List.of("Paris", "London", "Rome", "Berlin"),
                        "correctAnswer", "Paris", "hint", "It is in France"),
                "  paris ", "Explanation"));
        var lessons = java.util.stream.IntStream.range(0, 3)
                .mapToObj(index -> new SkillTreeAiGenerator.GeneratedLesson("Lesson " + index, "Summary", draftQuestions))
                .toList();
        var draft = new SkillTreeAiGenerator.GeneratedUnit("Unit", "Description", lessons, List.of());

        var result = generatorReturning(draft).generate("Source", student(), IngestionMode.APPEND_NEW_UNITS,
                null, List.of(), ignored -> { });

        var normalized = result.get(0).lessons().get(0).questions();
        assertThat(normalized.get(1).correctAnswer()).isEqualTo("Paris");
        assertThat(normalized.get(1).optionsJson())
                .containsOnlyKeys("choices")
                .containsEntry("choices", List.of("Paris", "London", "Rome", "Berlin"));
        assertThat(normalized.get(0).optionsJson()).isNull();
    }

    private SkillTreeAiGenerator generatorReturning(SkillTreeAiGenerator.GeneratedUnit draft) throws Exception {
        DynamicAiClientFactory factory = mock(DynamicAiClientFactory.class);
        ChatModel model = mock(ChatModel.class);
        when(factory.getIngestionClient(any(User.class))).thenReturn(model);
        when(model.call(any(org.springframework.ai.chat.prompt.Prompt.class))).thenReturn(chatResponse(draft));
        return new SkillTreeAiGenerator(factory);
    }

    private ChatResponse chatResponse(SkillTreeAiGenerator.GeneratedUnit draft) throws Exception {
        String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(draft);
        return new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
    }

    private List<SkillTreeAiGenerator.GeneratedQuestion> questions() {
        return List.of(
                new SkillTreeAiGenerator.GeneratedQuestion("FLASHCARD", 1, "Prompt", null, "Answer", "Explanation"),
                new SkillTreeAiGenerator.GeneratedQuestion("MCQ", 2, "Prompt",
                        Map.of("choices", List.of("A", "B", "C", "D")), "A", "Explanation"),
                new SkillTreeAiGenerator.GeneratedQuestion("CLOZE", 3, "Prompt", null, "Answer", "Explanation"),
                new SkillTreeAiGenerator.GeneratedQuestion("FEYNMAN_SHORT", 3, "Prompt", null, "Answer", "Explanation"));
    }

    private User student() {
        return new User("student@example.com", "hash", "Student");
    }
}
