package com.duy.edupath.ingestion;

import com.duy.edupath.auth.User;
import com.duy.edupath.auth.UserRepository;
import com.duy.edupath.common.MinioStorageService;
import com.duy.edupath.course.Course;
import com.duy.edupath.course.CourseRepository;
import com.duy.edupath.course.Unit;
import com.duy.edupath.course.UnitRepository;
import java.io.ByteArrayInputStream;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DocumentUploadService {

    private final CourseRepository courseRepository;
    private final UnitRepository unitRepository;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final MinioStorageService storageService;
    private final HybridDocumentParser parser;
    private final long maxUploadBytes;

    public DocumentUploadService(
            CourseRepository courseRepository,
            UnitRepository unitRepository,
            UserRepository userRepository,
            DocumentRepository documentRepository,
            MinioStorageService storageService,
            HybridDocumentParser parser,
            @Value("${spring.servlet.multipart.max-file-size:25MB}") DataSize maxUploadSize) {
        this.courseRepository = courseRepository;
        this.unitRepository = unitRepository;
        this.userRepository = userRepository;
        this.documentRepository = documentRepository;
        this.storageService = storageService;
        this.parser = parser;
        this.maxUploadBytes = maxUploadSize.toBytes();
    }

    @Transactional
    public DocumentEntity upload(
            UUID courseId,
            String email,
            IngestionMode mode,
            UUID targetUnitId,
            MultipartFile file) throws Exception {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course was not found."));
        Course course = courseRepository.findById(courseId)
                .filter(candidate -> candidate.getOwnerId().equals(user.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course was not found."));

        validateTargetUnit(course, mode, targetUnitId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a non-empty document.");
        }
        if (file.getSize() > maxUploadBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Document exceeds the upload size limit.");
        }

        String fileName = safeFilename(file.getOriginalFilename());
        byte[] content = file.getBytes();
        DetectedDocumentType detectedType;
        try {
            detectedType = parser.detectType(content, fileName);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }

        String objectKey = storageService.upload(
                fileName,
                detectedType.mimeType(),
                new ByteArrayInputStream(content),
                content.length);

        DocumentEntity document = new DocumentEntity();
        document.setCourseId(course.getId());
        document.setTargetUnitId(targetUnitId);
        document.setIngestionMode(mode.name());
        document.setFileName(fileName);
        document.setFileUrl(objectKey);
        document.setFileType(detectedType.fileType());
        try {
            // Flush inside the try block so a database failure cannot leave an orphaned MinIO object.
            return documentRepository.saveAndFlush(document);
        } catch (RuntimeException exception) {
            try {
                storageService.delete(objectKey);
            } catch (Exception cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    private void validateTargetUnit(Course course, IngestionMode mode, UUID targetUnitId) {
        if (mode == IngestionMode.APPEND_NEW_UNITS && targetUnitId != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "targetUnitId is only valid for MERGE_INTO_UNIT.");
        }
        if (mode == IngestionMode.MERGE_INTO_UNIT) {
            if (targetUnitId == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "targetUnitId is required for MERGE_INTO_UNIT.");
            }
            unitRepository.findById(targetUnitId)
                    .filter(candidate -> candidate.getCourseId().equals(course.getId()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target Unit was not found."));
        }
    }

    private String safeFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file must have a filename.");
        }
        int separator = Math.max(originalFilename.lastIndexOf('/'), originalFilename.lastIndexOf('\\'));
        String filename = originalFilename.substring(separator + 1).strip();
        if (filename.isBlank() || filename.length() > 255 || filename.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded filename is invalid.");
        }
        return filename;
    }
}
