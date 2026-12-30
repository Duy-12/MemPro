package com.duy.edupath.ingestion;

import java.util.UUID;

public record IngestionProgressEvent(
        UUID documentId,
        String status,
        int progress,
        String message,
        String errorCode) {

    public boolean isTerminal() {
        return "COMPLETED".equals(status) || "FAILED".equals(status);
    }
}
