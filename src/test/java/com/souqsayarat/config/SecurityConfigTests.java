package com.souqsayarat.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigTests {

    /**
     * Verifies development CORS patterns allow local Flutter origins but reject unrelated origins.
     */
    @Test
    void corsAllowsLocalFlutterWebOriginsOnly() {
        CorsConfigurationSource source = new SecurityConfig()
                .corsConfigurationSource("http://localhost:*,http://127.0.0.1:*");
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/listings");
        CorsConfiguration configuration = source.getCorsConfiguration(request);

        assertThat(configuration).isNotNull();
        assertThat(configuration.checkOrigin("http://localhost:64432"))
                .isEqualTo("http://localhost:64432");
        assertThat(configuration.checkOrigin("http://127.0.0.1:5000"))
                .isEqualTo("http://127.0.0.1:5000");
        assertThat(configuration.checkOrigin("https://example.com")).isNull();
        assertThat(configuration.getAllowedHeaders())
                .contains("Authorization", "Content-Type", "X-Request-Id");
        assertThat(configuration.getExposedHeaders())
                .contains("X-Request-Id", "X-RateLimit-Limit",
                        "X-RateLimit-Remaining", "Retry-After");
    }
}
