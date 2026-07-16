package com.souqsayarat.auth.infrastructure.notification;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecureRandomCodeGeneratorTests {

    /**
     * Verifies that generated codes honor the configured length and contain only digits.
     */
    @Test
    void generatesNumericCodesOfConfiguredLength() {
        SecureRandomCodeGenerator generator = new SecureRandomCodeGenerator(properties(6));

        for (int i = 0; i < 20; i++) {
            assertThat(generator.generate()).hasSize(6).containsOnlyDigits();
        }
    }

    /**
     * Verifies that repeated generations produce varying codes rather than a constant value.
     */
    @Test
    void generatesVaryingCodes() {
        SecureRandomCodeGenerator generator = new SecureRandomCodeGenerator(properties(8));

        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            codes.add(generator.generate());
        }

        assertThat(codes).hasSizeGreaterThan(1);
    }

    /**
     * Verifies that configuration binding rejects code lengths outside the supported range.
     */
    @Test
    void rejectsUnsupportedCodeLength() {
        assertThatThrownBy(() -> properties(3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 4 and 10");
    }

    /**
     * Creates delivery settings with the supplied code length for tests.
     *
     * @param codeLength configured code length
     * @return notification settings fixture
     */
    private NotificationProperties properties(int codeLength) {
        return new NotificationProperties("log", "", codeLength);
    }
}
