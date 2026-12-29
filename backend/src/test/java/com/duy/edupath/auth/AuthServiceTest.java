package com.duy.edupath.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void registerNormalizesEmailAndStoresOnlyEncodedPassword() {
        when(userRepository.existsByEmail("student@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secure-password")).thenReturn("encoded-password");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.createToken(any(User.class))).thenReturn("signed-token");

        AuthResponse response = authService.register(
                new RegisterRequest(" Student@Example.com ", "secure-password", "Student Name"));

        assertThat(response).isEqualTo(new AuthResponse("signed-token", "Bearer", "student@example.com"));
        verify(userRepository).saveAndFlush(org.mockito.ArgumentMatchers.argThat(user ->
                user.getEmail().equals("student@example.com")
                        && user.getPasswordHash().equals("encoded-password")
                        && user.getFullName().equals("Student Name")));
    }

    @Test
    void registerRejectsExistingEmail() {
        when(userRepository.existsByEmail("student@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Student@example.com", "secure-password", "Student Name")))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User("student@example.com", "encoded-password", "Student Name");
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded-password")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(
                new AuthRequest("student@example.com", "wrong-password")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void registerMapsConcurrentDuplicateToConflict() {
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(
                new org.springframework.dao.DataIntegrityViolationException("duplicate",
                        new java.sql.SQLException("duplicate email", "23505")));
        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("student@example.com", "secure-password", "Student")))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void rejectsPasswordsExceedingBcryptByteLimitBeforeEncodingOrMatching() {
        String password = "\u00e9".repeat(37);
        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("student@example.com", password, "Student")))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThatThrownBy(() -> authService.login(new AuthRequest("student@example.com", password)))
                .isInstanceOf(BadCredentialsException.class);
        org.mockito.Mockito.verifyNoInteractions(passwordEncoder, userRepository);
    }
}
