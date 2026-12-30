package com.duy.edupath.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class IngestionErrorClassifierTest {

    @Test
    void classifiesRecitationContentFilter() {
        RuntimeException failure = new RuntimeException("Error while extracting response",
                new IOException("Cannot deserialize finish_reason \"content_filter: RECITATION\""));

        assertThat(IngestionErrorClassifier.userMessage(failure))
                .contains("bộ lọc nội dung")
                .doesNotContain("RECITATION");
    }

    @Test
    void classifiesRateLimitAuthAndModelErrors() {
        assertThat(IngestionErrorClassifier.userMessage(new RuntimeException("429 quota exceeded")))
                .contains("rate limit");
        assertThat(IngestionErrorClassifier.userMessage(new RuntimeException("401 API key not valid")))
                .contains("API key");
        assertThat(IngestionErrorClassifier.userMessage(
                new RuntimeException("404 model not found for API version")))
                .contains("Model AI");
        assertThat(IngestionErrorClassifier.userMessage(new RuntimeException("Connection refused")))
                .contains("Không kết nối được");
    }

    @Test
    void unknownFailureGetsGenericMessageWithoutStackTrace() {
        assertThat(IngestionErrorClassifier.userMessage(new IllegalStateException("boom")))
                .contains("Xử lý tài liệu thất bại")
                .doesNotContain("boom");
    }

    @Test
    void classifyReturnsStableCodePerCategory() {
        assertThat(codeOf(new RuntimeException("finish_reason content_filter RECITATION")))
                .isEqualTo("INGESTION_CONTENT_FILTER");
        assertThat(codeOf(new RuntimeException("429 quota exceeded")))
                .isEqualTo("INGESTION_RATE_LIMIT");
        assertThat(codeOf(new RuntimeException("401 API key not valid")))
                .isEqualTo("INGESTION_AUTH");
        assertThat(codeOf(new RuntimeException("404 model not found for API version")))
                .isEqualTo("INGESTION_MODEL_NOT_FOUND");
        assertThat(codeOf(new RuntimeException("Connection refused")))
                .isEqualTo("INGESTION_CONNECTION");
        assertThat(codeOf(new RuntimeException("Document contains no pages")))
                .isEqualTo("INGESTION_UNREADABLE_FILE");
        assertThat(codeOf(new RuntimeException("Page count exceeds the configured limit")))
                .isEqualTo("INGESTION_TOO_LARGE");
        assertThat(codeOf(new IllegalStateException("boom")))
                .isEqualTo("INGESTION_UNKNOWN");
    }

    @Test
    void codePrefixRoundTripsThroughStoredErrorMessage() {
        IngestionErrorClassifier.Classification classification =
                IngestionErrorClassifier.classify(new RuntimeException("429 quota exceeded"));
        String stored = IngestionErrorClassifier.withCodePrefix(classification);

        assertThat(stored).startsWith("[INGESTION_RATE_LIMIT] ");
        assertThat(IngestionErrorClassifier.extractCode(stored)).isEqualTo("INGESTION_RATE_LIMIT");
    }

    @Test
    void extractCodeReturnsNullForLegacyMessageWithoutPrefix() {
        assertThat(IngestionErrorClassifier.extractCode("Xử lý tài liệu thất bại.")).isNull();
        assertThat(IngestionErrorClassifier.extractCode(null)).isNull();
        assertThat(IngestionErrorClassifier.extractCode("[SOMETHING_ELSE] hi")).isNull();
    }

    private static String codeOf(Throwable failure) {
        return IngestionErrorClassifier.classify(failure).code();
    }
}
