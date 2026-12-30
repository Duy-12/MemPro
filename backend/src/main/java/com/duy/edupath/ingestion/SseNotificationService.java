package com.duy.edupath.ingestion;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class SseNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(SseNotificationService.class);
    private static final long STREAM_TIMEOUT_MILLIS = TimeUnit.MINUTES.toMillis(30);

    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, IngestionProgressEvent> activeEvents = new ConcurrentHashMap<>();

    public synchronized SseEmitter subscribe(UUID documentId, Supplier<DocumentEntity> documentSupplier) {
        IngestionProgressEvent current = activeEvents.get(documentId);
        IngestionProgressEvent initial = current == null ? fromDocument(documentSupplier.get()) : current;
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MILLIS);
        CopyOnWriteArrayList<SseEmitter> documentEmitters =
                emitters.computeIfAbsent(documentId, ignored -> new CopyOnWriteArrayList<>());
        documentEmitters.add(emitter);
        emitter.onCompletion(() -> removeEmitter(documentId, emitter));
        emitter.onTimeout(() -> removeEmitter(documentId, emitter));
        emitter.onError(error -> removeEmitter(documentId, emitter));

        send(emitter, initial);
        if (initial.isTerminal()) {
            emitter.complete();
            removeEmitter(documentId, emitter);
        }
        return emitter;
    }

    public synchronized void publish(IngestionProgressEvent event) {
        if (event.isTerminal()) {
            activeEvents.remove(event.documentId());
        } else {
            activeEvents.put(event.documentId(), event);
        }

        CopyOnWriteArrayList<SseEmitter> documentEmitters = emitters.get(event.documentId());
        if (documentEmitters == null) {
            return;
        }
        for (SseEmitter emitter : documentEmitters) {
            send(emitter, event);
            if (event.isTerminal()) {
                emitter.complete();
                removeEmitter(event.documentId(), emitter);
            }
        }
    }

    private void send(SseEmitter emitter, IngestionProgressEvent event) {
        String eventName = event.isTerminal()
                ? event.status().toLowerCase(java.util.Locale.ROOT)
                : "progress";
        try {
            emitter.send(SseEmitter.event().name(eventName).data(event));
        } catch (IOException | IllegalStateException exception) {
            logger.warn("Could not send ingestion event for document {}", event.documentId(), exception);
            emitter.completeWithError(exception);
            removeEmitter(event.documentId(), emitter);
        }
    }

    private IngestionProgressEvent fromDocument(DocumentEntity document) {
        int progress = switch (document.getParseStatus()) {
            case "COMPLETED", "FAILED" -> 100;
            case "PROCESSING" -> 1;
            default -> 0;
        };
        String message = switch (document.getParseStatus()) {
            case "COMPLETED" -> "Document processing completed.";
            case "FAILED" -> document.getErrorMessage();
            case "PROCESSING" -> "Document processing is in progress.";
            default -> "Document is queued for processing.";
        };
        return new IngestionProgressEvent(document.getId(), document.getParseStatus(), progress, message,
                IngestionErrorClassifier.extractCode(document.getErrorMessage()));
    }

    private synchronized void removeEmitter(UUID documentId, SseEmitter emitter) {
        emitters.computeIfPresent(documentId, (id, documentEmitters) -> {
            documentEmitters.remove(emitter);
            return documentEmitters.isEmpty() ? null : documentEmitters;
        });
    }
}
