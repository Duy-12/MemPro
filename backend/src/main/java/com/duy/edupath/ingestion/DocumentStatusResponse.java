package com.duy.edupath.ingestion;

import java.time.Instant;
import java.util.UUID;

public record DocumentStatusResponse(
        UUID documentId,
        String status,
        String fileName,
        String fileType,
        String errorMessage,
        Instant createdAt) {

    static DocumentStatusResponse from(DocumentEntity document) {
        return new DocumentStatusResponse(
                document.getId(),
                document.getParseStatus(),
                document.getFileName(),
                document.getFileType(),
                document.getErrorMessage(),
                document.getCreatedAt());
    }
}
