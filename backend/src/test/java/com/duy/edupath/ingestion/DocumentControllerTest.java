package com.duy.edupath.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class DocumentControllerTest {
    @Test
    void terminalStreamUsesFreshPersistedStateAndCloses() throws Exception {
        DocumentAccessService access = mock(DocumentAccessService.class);
        DocumentEntity stale = new DocumentEntity();
        stale.setId(UUID.randomUUID());
        stale.setParseStatus("PROCESSING");
        DocumentEntity completed = new DocumentEntity();
        completed.setId(stale.getId());
        completed.setParseStatus("COMPLETED");
        when(access.getOwnedDocument(stale.getId(), "student@example.com")).thenReturn(stale, completed);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new DocumentController(
                mock(DocumentUploadService.class), access, mock(DocumentIngestionService.class),
                new SseNotificationService())).build();
        var result = mvc.perform(get("/api/v1/documents/{id}/stream", stale.getId())
                        .principal(new UsernamePasswordAuthenticationToken("student@example.com", null)))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(result)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("event:completed")));
        verify(access, times(2)).getOwnedDocument(stale.getId(), "student@example.com");
    }

    @Test
    void fullQueueMarksUploadedDocumentFailedAndReturns503() throws Exception {
        DocumentUploadService upload = mock(DocumentUploadService.class);
        DocumentIngestionService worker = mock(DocumentIngestionService.class);
        DocumentEntity document = new DocumentEntity();
        document.setId(UUID.randomUUID());
        UUID courseId = UUID.randomUUID();
        when(upload.upload(eq(courseId), anyString(), any(), isNull(), any())).thenReturn(document);
        doThrow(new TaskRejectedException("full")).when(worker).processAsync(document.getId(), "student@example.com");
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new DocumentController(upload,
                mock(DocumentAccessService.class), worker, new SseNotificationService())).build();
        mvc.perform(multipart("/api/v1/courses/{id}/documents", courseId)
                        .file(new MockMultipartFile("file", "notes.pdf", "application/pdf", new byte[]{1}))
                        .principal(new UsernamePasswordAuthenticationToken("student@example.com", null)))
                .andExpect(status().isServiceUnavailable());
        verify(worker).reject(document.getId());
    }

    @Test
    void workerDoesNotExposeUpstreamSecretsInFailureStatus() {
        DocumentRepository documents = mock(DocumentRepository.class);
        IngestionPersistenceService persistence = mock(IngestionPersistenceService.class);
        SseNotificationService notifications = mock(SseNotificationService.class);
        UUID id = UUID.randomUUID();
        when(documents.findById(id)).thenThrow(new IllegalStateException("upstream-secret-token"));
        new DocumentIngestionService(documents, mock(com.duy.edupath.common.MinioStorageService.class),
                mock(com.duy.edupath.auth.AiSettingsService.class), mock(HybridDocumentParser.class),
                mock(SkillTreeAiGenerator.class), persistence, notifications).processAsync(id, "student@example.com");
        var message = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(persistence).markFailed(eq(id), message.capture());
        assertThat(message.getValue()).doesNotContain("upstream-secret-token");
        verify(notifications).publish(argThat(event -> event.isTerminal()
                && !event.message().contains("upstream-secret-token")));
    }
}
