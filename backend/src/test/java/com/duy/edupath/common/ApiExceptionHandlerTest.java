package com.duy.edupath.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.duy.edupath.auth.EmailAlreadyExistsException;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void emailAlreadyExistsKeepsConflictDetailAndAddsSpecificCode() {
        ProblemDetail problem = handler.handleEmailAlreadyExists(new EmailAlreadyExistsException());

        assertThat(problem.getStatus()).isEqualTo(409);
        assertThat(problem.getDetail()).isEqualTo("An account with this email already exists.");
        assertThat(problem.getProperties()).containsEntry("code", "EMAIL_ALREADY_EXISTS");
    }

    @Test
    void badCredentialsKeepsUnauthorizedDetailAndAddsSpecificCode() {
        ProblemDetail problem = handler.handleBadCredentials(
                new BadCredentialsException("Invalid email or password."));

        assertThat(problem.getStatus()).isEqualTo(401);
        assertThat(problem.getDetail()).isEqualTo("Invalid email or password.");
        assertThat(problem.getProperties()).containsEntry("code", "INVALID_CREDENTIALS");
    }

    @Test
    void responseStatusExceptionsMapCodeByStatusAndKeepReason() {
        assertCode(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
        assertCode(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        assertCode(HttpStatus.FORBIDDEN, "FORBIDDEN");
        assertCode(HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertCode(HttpStatus.CONFLICT, "CONFLICT");
        assertCode(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE");
        assertCode(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE");
        assertCode(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR");
    }

    @Test
    void validationFailureIs400WithFieldDetail() throws Exception {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "title", "must not be blank"));
        MethodParameter parameter = new MethodParameter(
                getClass().getDeclaredMethod("dummy", String.class), 0);

        ProblemDetail problem = handler.handleValidation(
                new MethodArgumentNotValidException(parameter, bindingResult));

        assertThat(problem.getStatus()).isEqualTo(400);
        assertThat(problem.getDetail()).contains("title: must not be blank");
        assertThat(problem.getProperties()).containsEntry("code", "VALIDATION_ERROR");
    }

    @Test
    void maxUploadSizeIs413() {
        ProblemDetail problem = handler.handleMaxUploadSize(new MaxUploadSizeExceededException(1024));

        assertThat(problem.getStatus()).isEqualTo(413);
        assertThat(problem.getProperties()).containsEntry("code", "PAYLOAD_TOO_LARGE");
    }

    @Test
    void accessDeniedIs403() {
        ProblemDetail problem = handler.handleAccessDenied(new AccessDeniedException("nope"));

        assertThat(problem.getStatus()).isEqualTo(403);
        assertThat(problem.getProperties()).containsEntry("code", "FORBIDDEN");
    }

    @Test
    void unexpectedExceptionIs500WithoutLeakingMessage() {
        ProblemDetail problem = handler.handleUnexpected(new IllegalStateException("db password is x"));

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getDetail()).isEqualTo("Internal server error.");
        assertThat(problem.getProperties()).containsEntry("code", "INTERNAL_ERROR");
    }

    @Test
    void springMvcErrorResponseKeepsItsOwnStatusInsteadOf500() {
        ProblemDetail problem = handler.handleUnexpected(
                new HttpMediaTypeNotSupportedException("text/plain"));

        assertThat(problem.getStatus()).isEqualTo(415);
        assertThat(problem.getProperties()).containsEntry("code", "VALIDATION_ERROR");
    }

    private void assertCode(HttpStatus status, String expectedCode) {
        ProblemDetail problem = handler.handleResponseStatus(
                new ResponseStatusException(status, "reason for " + status.value()));

        assertThat(problem.getStatus()).isEqualTo(status.value());
        assertThat(problem.getDetail()).isEqualTo("reason for " + status.value());
        assertThat(problem.getProperties()).containsEntry("code", expectedCode);
    }

    @SuppressWarnings("unused")
    private void dummy(String value) {
    }
}
