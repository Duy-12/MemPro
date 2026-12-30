package com.duy.edupath.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DocumentStatusResponseTest {

    @Test
    void derivesErrorCodeFromStoredMessagePrefix() {
        DocumentEntity document = new DocumentEntity();
        document.setParseStatus("FAILED");
        document.setErrorMessage("[INGESTION_AUTH] API key AI không hợp lệ");

        DocumentStatusResponse response = DocumentStatusResponse.from(document);

        assertThat(response.errorCode()).isEqualTo("INGESTION_AUTH");
        assertThat(response.errorMessage()).startsWith("[INGESTION_AUTH] ");
    }

    @Test
    void legacyFailureWithoutPrefixHasNullErrorCode() {
        DocumentEntity document = new DocumentEntity();
        document.setParseStatus("FAILED");
        document.setErrorMessage("Document processing failed.");

        assertThat(DocumentStatusResponse.from(document).errorCode()).isNull();
    }
}
