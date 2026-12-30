package com.duy.edupath.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.duy.edupath.auth.User;
import com.duy.edupath.config.DynamicAiClientFactory;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

class FeynmanGradingServiceTest {

    private FeynmanGradingService serviceReturning(String json) {
        DynamicAiClientFactory factory = mock(DynamicAiClientFactory.class);
        ChatModel chatModel = mock(ChatModel.class);
        when(factory.getStudyClient(any(User.class))).thenReturn(chatModel);
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(json)))));
        return new FeynmanGradingService(factory);
    }

    private User user() {
        User user = new User("student@example.com", "hash", "Student");
        return user;
    }

    @Test
    void scoreAtThresholdPassesWithSplitFeedback() {
        var service = serviceReturning(
                "{\"scorePercent\":75,\"aiFeedbackCorrect\":\"Nắm đúng định nghĩa\","
                        + "\"aiFeedbackMissing\":\"Thiếu ví dụ\"}");

        var result = service.grade(user(), "Prompt", "Reference", "Explanation");

        assertThat(result.scorePercent()).isEqualTo(75);
        assertThat(result.isPassed()).isTrue();
        assertThat(result.aiFeedbackCorrect()).isEqualTo("Nắm đúng định nghĩa");
        assertThat(result.aiFeedbackMissing()).isEqualTo("Thiếu ví dụ");
    }

    @Test
    void scoreBelowThresholdFails() {
        var service = serviceReturning(
                "{\"scorePercent\":74,\"aiFeedbackCorrect\":\"Một phần\",\"aiFeedbackMissing\":\"Ý chính\"}");

        var result = service.grade(user(), "Prompt", "Reference", "Explanation");

        assertThat(result.isPassed()).isFalse();
        assertThat(result.aiFeedbackMissing()).isEqualTo("Ý chính");
    }

    @Test
    void scoreIsClampedAndBlankFeedbackGetsFallback() {
        var service = serviceReturning(
                "{\"scorePercent\":140,\"aiFeedbackCorrect\":\"\",\"aiFeedbackMissing\":null}");

        var result = service.grade(user(), "Prompt", "Reference", "Explanation");

        assertThat(result.scorePercent()).isEqualTo(100);
        assertThat(result.isPassed()).isTrue();
        assertThat(result.aiFeedbackCorrect()).isNotBlank();
        assertThat(result.aiFeedbackMissing()).isNotBlank();
    }
}
