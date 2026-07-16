package com.souqsayarat.auth.application;

import com.souqsayarat.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptServiceTests {

    private MutableClock clock;
    private LoginAttemptService service;

    /**
     * Creates a fresh limiter and controllable clock before each test.
     */
    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-07-16T12:00:00Z"));
        service = new LoginAttemptService(clock);
    }

    /**
     * Verifies the fifth failure starts at 30 seconds and the next delay doubles.
     */
    @Test
    void appliesExponentialBackoffAfterFiveConsecutiveFailures() {
        for (int attempt = 1; attempt <= 5; attempt++) {
            assertThat(service.isAllowed("dealer@example.com")).isTrue();
            service.recordFailure("dealer@example.com");
        }

        assertThat(service.isAllowed("dealer@example.com")).isFalse();
        clock.advance(Duration.ofSeconds(29));
        assertThat(service.isAllowed("dealer@example.com")).isFalse();
        clock.advance(Duration.ofSeconds(1));
        assertThat(service.isAllowed("dealer@example.com")).isTrue();

        service.recordFailure("dealer@example.com");
        assertThat(service.isAllowed("dealer@example.com")).isFalse();
        clock.advance(Duration.ofSeconds(59));
        assertThat(service.isAllowed("dealer@example.com")).isFalse();
        clock.advance(Duration.ofSeconds(1));
        assertThat(service.isAllowed("dealer@example.com")).isTrue();
    }

    /**
     * Verifies exponential growth never delays an account for more than 15 minutes.
     */
    @Test
    void capsBackoffAtFifteenMinutes() {
        for (int attempt = 1; attempt <= 5; attempt++) {
            service.recordFailure("dealer@example.com");
        }

        for (int delaySeconds : new int[]{30, 60, 120, 240, 480}) {
            clock.advance(Duration.ofSeconds(delaySeconds));
            assertThat(service.isAllowed("dealer@example.com")).isTrue();
            service.recordFailure("dealer@example.com");
        }

        assertThat(service.isAllowed("dealer@example.com")).isFalse();
        clock.advance(Duration.ofSeconds(899));
        assertThat(service.isAllowed("dealer@example.com")).isFalse();
        clock.advance(Duration.ofSeconds(1));
        assertThat(service.isAllowed("dealer@example.com")).isTrue();
    }

    /**
     * Verifies email keys ignore casing, remain isolated, and reset after successful login.
     */
    @Test
    void normalizesEmailAndResetsFailuresOnSuccess() {
        for (int attempt = 1; attempt <= 5; attempt++) {
            service.recordFailure(attempt % 2 == 0
                    ? "DEALER@example.com"
                    : "dealer@EXAMPLE.com");
        }

        assertThat(service.isAllowed("Dealer@Example.Com")).isFalse();
        assertThat(service.isAllowed("other@example.com")).isTrue();

        service.recordSuccess("DEALER@EXAMPLE.COM");
        assertThat(service.isAllowed("dealer@example.com")).isTrue();

        for (int attempt = 1; attempt <= 4; attempt++) {
            service.recordFailure("dealer@example.com");
        }
        assertThat(service.isAllowed("dealer@example.com")).isTrue();
    }
}
