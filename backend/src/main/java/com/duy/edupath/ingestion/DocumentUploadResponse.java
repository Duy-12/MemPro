package com.duy.edupath.ingestion;

import java.util.UUID;

public record DocumentUploadResponse(UUID documentId, String status, String streamUrl) {
}
