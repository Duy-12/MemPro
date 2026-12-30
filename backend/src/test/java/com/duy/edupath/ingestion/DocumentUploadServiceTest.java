package com.duy.edupath.ingestion;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duy.edupath.auth.User;
import com.duy.edupath.auth.UserRepository;
import com.duy.edupath.common.MinioStorageService;
import com.duy.edupath.course.Course;
import com.duy.edupath.course.CourseRepository;
import com.duy.edupath.course.UnitRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

class DocumentUploadServiceTest {

    @Test
    void deletesUploadedObjectWhenDatabaseSaveFails() throws Exception {
        CourseRepository courses = mock(CourseRepository.class);
        UserRepository users = mock(UserRepository.class);
        DocumentRepository documents = mock(DocumentRepository.class);
        MinioStorageService storage = mock(MinioStorageService.class);
        HybridDocumentParser parser = mock(HybridDocumentParser.class);

        UUID userId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        User user = new User("student@example.com", "hash", "Student");
        user.setId(userId);
        Course course = new Course();
        course.setId(courseId);
        course.setOwnerId(userId);

        when(users.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(courses.findById(courseId)).thenReturn(Optional.of(course));
        when(parser.detectType(any(), eq("notes.pdf")))
                .thenReturn(new DetectedDocumentType("pdf", "application/pdf", true, false));
        when(storage.upload(eq("notes.pdf"), eq("application/pdf"), any(), anyLong()))
                .thenReturn("object-key.pdf");
        when(documents.saveAndFlush(any(DocumentEntity.class)))
                .thenThrow(new IllegalStateException("database unavailable"));

        DocumentUploadService service = new DocumentUploadService(
                courses,
                mock(UnitRepository.class),
                users,
                documents,
                storage,
                parser,
                DataSize.ofMegabytes(25));
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.pdf", "application/pdf", new byte[] {1, 2, 3});

        assertThatThrownBy(() -> service.upload(
                        courseId, "student@example.com", IngestionMode.APPEND_NEW_UNITS, null, file))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("database unavailable");
        verify(storage).delete("object-key.pdf");
    }
}
