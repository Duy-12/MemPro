package com.duy.edupath.learning;

import com.duy.edupath.learning.LearningDtos.AttemptResponse;
import com.duy.edupath.learning.LearningDtos.CompleteSessionResponse;
import com.duy.edupath.learning.LearningDtos.StartSessionResponse;
import com.duy.edupath.learning.LearningDtos.SubmitAttemptRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class LearningController {

    private final LearningService learningService;

    public LearningController(LearningService learningService) {
        this.learningService = learningService;
    }

    @PostMapping("/nodes/{nodeId}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public StartSessionResponse startSession(Authentication authentication, @PathVariable UUID nodeId) {
        return learningService.startSession(authentication.getName(), nodeId);
    }

    @GetMapping("/sessions/{sessionId}")
    public StartSessionResponse getSession(Authentication authentication, @PathVariable UUID sessionId) {
        return learningService.getSession(authentication.getName(), sessionId);
    }

    @PostMapping("/sessions/{sessionId}/attempts")
    public AttemptResponse submitAttempt(
            Authentication authentication,
            @PathVariable UUID sessionId,
            @Valid @RequestBody SubmitAttemptRequest request) {
        return learningService.submitAttempt(authentication.getName(), sessionId, request);
    }

    @PostMapping("/sessions/{sessionId}/complete")
    public CompleteSessionResponse completeSession(Authentication authentication, @PathVariable UUID sessionId) {
        return learningService.completeSession(authentication.getName(), sessionId);
    }
}
