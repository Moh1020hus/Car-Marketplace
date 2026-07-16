package com.souqsayarat.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionConfigurationValidatorTests {

    /**
     * Verifies that all known local fallback values are rejected for the production profile.
     */
    @Test
    void rejectsLocalDefaults() {
        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                "change-me",
                "change-me-to-a-random-32-byte-minimum-secret-before-deploying",
                "souq-sayarat",
                "change-me-minio-secret",
                "http://localhost:*",
                "log"
        );

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unsafe production configuration")
                .hasMessageContaining("jwt.secret")
                .hasMessageContaining("allowed-origin-patterns")
                .hasMessageContaining("notification.channel");
    }

    /**
     * Verifies that sufficiently strong secrets and deployed HTTPS origins pass production validation.
     */
    @Test
    void acceptsProductionValues() {
        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(
                "database-password-with-entropy",
                "jwt-signing-secret-with-at-least-thirty-two-characters",
                "production-access-key",
                "production-storage-secret-value",
                "https://app.souqsayarat.example",
                "smtp"
        );

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }
}
