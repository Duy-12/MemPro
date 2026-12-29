package com.duy.edupath.ingestion;

import com.duy.edupath.auth.User;
import com.duy.edupath.auth.UserRepository;
import com.duy.edupath.course.CourseRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DocumentAccessService {

    private final DocumentRepository documentRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

    public DocumentAccessService(
            DocumentRepository documentRepository,
            CourseRepository courseRepository,
            UserRepository userRepository) {
        this.documentRepository = documentRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public DocumentEntity getOwnedDocument(UUID documentId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document was not found."));
        DocumentEntity document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document was not found."));
        boolean owned = courseRepository.findById(document.getCourseId())
                .map(course -> course.getOwnerId().equals(user.getId()))
                .orElse(false);
        if (!owned) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document was not found.");
        }
        return document;
    }
}
