package com.duy.edupath.ingestion;

import com.duy.edupath.auth.AiSettingsService;
import com.duy.edupath.auth.User;
import com.duy.edupath.common.MinioStorageService;
import com.duy.edupath.course.LessonNode;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class DocumentIngestionService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentIngestionService.class);

    private final DocumentRepository documentRepository;
    private final MinioStorageService storageService;
    private final AiSettingsService aiSettingsService;
    private final HybridDocumentParser parser;
    private final SkillTreeAiGenerator generator;
    private final IngestionPersistenceService persistenceService;
    private final SseNotificationService notificationService;

    public DocumentIngestionService(
            DocumentRepository documentRepository,
            MinioStorageService storageService,
            AiSettingsService aiSettingsService,
            HybridDocumentParser parser,
            SkillTreeAiGenerator generator,
            IngestionPersistenceService persistenceService,
            SseNotificationService notificationService) {
        this.documentRepository = documentRepository;
        this.storageService = storageService;
        this.aiSettingsService = aiSettingsService;
        this.parser = parser;
        this.generator = generator;
        this.persistenceService = persistenceService;
        this.notificationService = notificationService;
    }

    @Async("ingestionExecutor")
    public void processAsync(UUID documentId, String email) {
        try {
            DocumentEntity document = documentRepository.findById(documentId)
                    .orElseThrow(() -> new IllegalStateException("Queued document no longer exists."));
            persistenceService.markProcessing(documentId);
            publish(documentId, "PROCESSING", 5, "Document processing started.");
            User user = aiSettingsService.findUser(email);

            byte[] content;
            try (InputStream input = storageService.download(document.getFileUrl())) {
                content = input.readAllBytes();
            }
            ParsedDocument parsed = parser.parse(
                    content,
                    document.getFileName(),
                    user,
                    percentage -> publish(documentId, "PROCESSING", percentage, "Extracting document content."));
            persistenceService.saveExtractedMarkdown(documentId, parsed.markdown());
            if (parsed.visionFallbackPages() > 0) {
                publish(documentId, "PROCESSING", 35,
                        "Đã trích xuất nội dung; " + parsed.visionFallbackPages()
                                + " trang AI Vision lỗi đã dùng text dự phòng/bỏ qua.");
            }

            IngestionMode mode = IngestionMode.valueOf(document.getIngestionMode());
            List<LessonNode> targetNodes = mode == IngestionMode.MERGE_INTO_UNIT
                    ? persistenceService.findTargetNodes(document.getCourseId(), document.getTargetUnitId())
                    : List.of();
            List<SkillTreeAiGenerator.GeneratedUnit> generated = generator.generate(
                    parsed.markdown(),
                    user,
                    mode,
                    document.getTargetUnitId(),
                    targetNodes,
                    percentage -> publish(documentId, "PROCESSING", percentage, "Generating the Skill Tree."));
            persistenceService.complete(documentId, generated);
            publish(documentId, "COMPLETED", 100, "Document processing completed.");
        } catch (Exception exception) {
            logger.error("Document ingestion failed for {}", documentId, exception);
            IngestionErrorClassifier.Classification failure =
                    IngestionErrorClassifier.classify(exception);
            String message = IngestionErrorClassifier.withCodePrefix(failure);
            persistenceService.markFailed(documentId, message);
            publish(documentId, "FAILED", 100, message, failure.code());
        }
    }

    public void reject(UUID documentId) {
        String message = IngestionErrorClassifier.withCodePrefix(
                IngestionErrorClassifier.QUEUE_FULL_CODE,
                "Document processing queue is full. Upload again later.");
        persistenceService.markFailed(documentId, message);
        publish(documentId, "FAILED", 100, message, IngestionErrorClassifier.QUEUE_FULL_CODE);
    }

    private void publish(UUID documentId, String status, int progress, String message) {
        publish(documentId, status, progress, message, null);
    }

    private void publish(UUID documentId, String status, int progress, String message, String errorCode) {
        notificationService.publish(
                new IngestionProgressEvent(documentId, status, progress, message, errorCode));
    }
}
