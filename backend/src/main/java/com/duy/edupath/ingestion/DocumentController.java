package com.duy.edupath.ingestion;

import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1")
public class DocumentController {

    private final DocumentUploadService uploadService;
    private final DocumentAccessService accessService;
    private final DocumentIngestionService ingestionService;
    private final SseNotificationService notificationService;

    public DocumentController(
            DocumentUploadService uploadService,
            DocumentAccessService accessService,
            DocumentIngestionService ingestionService,
            SseNotificationService notificationService) {
        this.uploadService = uploadService;
        this.accessService = accessService;
        this.ingestionService = ingestionService;
        this.notificationService = notificationService;
    }

    @PostMapping(
            path = "/courses/{courseId}/documents",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentUploadResponse> upload(
            @PathVariable UUID courseId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "APPEND_NEW_UNITS") IngestionMode ingestionMode,
            @RequestParam(required = false) UUID targetUnitId,
            Authentication authentication) throws Exception {
        DocumentEntity document = uploadService.upload(
                courseId, authentication.getName(), ingestionMode, targetUnitId, file);
        try {
            ingestionService.processAsync(document.getId(), authentication.getName());
        } catch (TaskRejectedException exception) {
            ingestionService.reject(document.getId());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Document processing queue is full. Try uploading again later.");
        }
        return ResponseEntity.accepted().body(new DocumentUploadResponse(
                document.getId(),
                document.getParseStatus(),
                "/api/v1/documents/" + document.getId() + "/stream"));
    }

    @GetMapping("/documents/{documentId}")
    public DocumentStatusResponse status(
            @PathVariable UUID documentId,
            Authentication authentication) {
        return DocumentStatusResponse.from(
                accessService.getOwnedDocument(documentId, authentication.getName()));
    }

    @GetMapping(path = "/documents/{documentId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(
            @PathVariable UUID documentId,
            Authentication authentication) {
        accessService.getOwnedDocument(documentId, authentication.getName());
        return notificationService.subscribe(documentId,
                () -> accessService.getOwnedDocument(documentId, authentication.getName()));
    }
}
