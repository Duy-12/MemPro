package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class SecurityConfigTest {

    @Test
    void usesConfiguredCorsOrigins() {
        SecurityConfig config = new SecurityConfig("https://app.example.com, http://localhost:5173");

        var cors = config.corsConfigurationSource()
                .getCorsConfiguration(new MockHttpServletRequest("GET", "/api/v1/courses"));

        assertThat(cors).isNotNull();
        assertThat(cors.getAllowedOrigins())
                .containsExactly("https://app.example.com", "http://localhost:5173");
    }

    @Test
    void rejectsBlankCorsOrigins() {
        assertThatThrownBy(() -> new SecurityConfig(" , "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("app.cors.allowed-origins");
    }
}
