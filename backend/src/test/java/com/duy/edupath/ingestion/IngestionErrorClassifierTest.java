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
}
