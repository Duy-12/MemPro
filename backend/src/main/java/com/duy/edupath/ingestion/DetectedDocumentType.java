package com.duy.edupath.ingestion;

public record DetectedDocumentType(String fileType, String mimeType, boolean pdf, boolean image) {
}
