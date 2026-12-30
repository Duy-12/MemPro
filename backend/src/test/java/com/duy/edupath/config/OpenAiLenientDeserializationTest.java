package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.openai.api.OpenAiApi;

class OpenAiLenientDeserializationTest {

    private final ObjectMapper mapper = DynamicAiClientFactory.lenientOpenAiObjectMapper();

    @Test
    void mapsGeminiRecitationFinishReasonToContentFilter() throws Exception {
        String json = """
                {"id":"chatcmpl-1","object":"chat.completion","created":1,"model":"gemini-3.5-flash-lite",
                 "choices":[{"index":0,"finish_reason":"content_filter: RECITATION",
                   "message":{"role":"assistant","content":""}}]}
                """;

        OpenAiApi.ChatCompletion completion = mapper.readValue(json, OpenAiApi.ChatCompletion.class);

        assertThat(completion.choices()).hasSize(1);
        assertThat(completion.choices().get(0).finishReason())
                .isEqualTo(OpenAiApi.ChatCompletionFinishReason.CONTENT_FILTER);
    }

    @Test
    void unknownFinishReasonBecomesNullInsteadOfCrashing() throws Exception {
        String json = """
                {"id":"chatcmpl-2","object":"chat.completion","created":1,"model":"some-model",
                 "choices":[{"index":0,"finish_reason":"some_future_reason",
                   "message":{"role":"assistant","content":"hello"}}]}
                """;

        OpenAiApi.ChatCompletion completion = mapper.readValue(json, OpenAiApi.ChatCompletion.class);

        assertThat(completion.choices().get(0).finishReason()).isNull();
        assertThat(completion.choices().get(0).message().content()).isEqualTo("hello");
    }

    @Test
    void standardFinishReasonsStillParse() throws Exception {
        String json = """
                {"id":"chatcmpl-3","object":"chat.completion","created":1,"model":"m",
                 "choices":[{"index":0,"finish_reason":"stop",
                   "message":{"role":"assistant","content":"done"}}]}
                """;

        OpenAiApi.ChatCompletion completion = mapper.readValue(json, OpenAiApi.ChatCompletion.class);

        assertThat(completion.choices().get(0).finishReason())
                .isEqualTo(OpenAiApi.ChatCompletionFinishReason.STOP);
    }
}
