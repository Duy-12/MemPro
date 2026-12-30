package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.duy.edupath.auth.JwtService;
import com.duy.edupath.auth.UserRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesTokenForExistingUser() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        UserRepository users = mock(UserRepository.class);
        FilterChain chain = mock(FilterChain.class);
        when(jwtService.extractSubject("token")).thenReturn("student@example.com");
        when(users.existsByEmail("student@example.com")).thenReturn(true);
        MockHttpServletRequest request = requestWithToken();
        MockHttpServletResponse response = new MockHttpServletResponse();

        new JwtAuthenticationFilter(jwtService, users).doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                .isEqualTo("student@example.com");
        verify(chain).doFilter(request, response);
    }

    @Test
    void rejectsTokenForDeletedUser() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        UserRepository users = mock(UserRepository.class);
        FilterChain chain = mock(FilterChain.class);
        when(jwtService.extractSubject("token")).thenReturn("deleted@example.com");
        when(users.existsByEmail("deleted@example.com")).thenReturn(false);
        MockHttpServletRequest request = requestWithToken();
        MockHttpServletResponse response = new MockHttpServletResponse();

        new JwtAuthenticationFilter(jwtService, users).doFilter(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(request, response);
    }

    private MockHttpServletRequest requestWithToken() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/courses");
        request.addHeader("Authorization", "Bearer token");
        return request;
    }
}
