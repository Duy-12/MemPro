package com.duy.edupath.ingestion;

public record ParsedDocument(String markdown, String fileType, int visionFallbackPages) {

    public ParsedDocument(String markdown, String fileType) {
        this(markdown, fileType, 0);
    }
}
