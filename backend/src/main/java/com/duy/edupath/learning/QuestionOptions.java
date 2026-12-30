package com.duy.edupath.learning;

import java.util.List;
import java.util.Map;

/**
 * Sanitizes AI-generated {@code optionsJson} before it is persisted or sent to
 * the client. Only MCQ questions carry options, and only the {@code choices}
 * array may survive: extra keys from the model (e.g. a leaked
 * {@code correctAnswer}) must never reach the client.
 */
public final class QuestionOptions {

    private QuestionOptions() {
    }

    public static Map<String, Object> sanitize(String questionType, Map<String, Object> optionsJson) {
        if (!"MCQ".equals(questionType) || optionsJson == null) {
            return null;
        }
        Object choices = optionsJson.get("choices");
        if (!(choices instanceof List<?> choiceList)) {
            return Map.of("choices", List.of());
        }
        List<String> stringChoices = choiceList.stream()
                .filter(choice -> choice instanceof String)
                .map(choice -> (String) choice)
                .toList();
        return Map.of("choices", stringChoices);
    }
}
