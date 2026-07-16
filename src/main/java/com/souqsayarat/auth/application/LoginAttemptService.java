package com.souqsayarat.auth.application;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class LoginAttemptService {

    private static final int FAILURE_THRESHOLD = 5;
    private static final Duration INITIAL_BACKOFF = Duration.ofSeconds(30);
    private static final Duration MAXIMUM_BACKOFF = Duration.ofMinutes(15);
    private static final Duration ATTEMPT_RETENTION = Duration.ofHours(24);
    private static final long CLEANUP_INTERVAL = 1_000;

    private final Clock clock;
    private final Map<String, AttemptState> attempts = new ConcurrentHashMap<>();
    private final AtomicLong recordedFailures = new AtomicLong();

    /**
     * Creates the account-keyed login brake with a deterministic clock.
     *
     * @param clock clock used to calculate retry delays and stale-entry expiry
     */
    public LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    /**
     * Reports whether another password attempt is currently allowed for an email address.
     *
     * @param email email supplied to the login endpoint
     * @return {@code true} when the account key is not inside its backoff window
     */
    public boolean isAllowed(String email) {
        AttemptState state = attempts.get(keyFor(email));
        return state == null || !clock.instant().isBefore(state.blockedUntil());
    }

    /**
     * Records a failed credential check and starts or increases exponential backoff.
     *
     * @param email email supplied to the failed login attempt
     */
    public void recordFailure(String email) {
        Instant now = clock.instant();
        Instant staleBefore = now.minus(ATTEMPT_RETENTION);
        attempts.compute(keyFor(email), (ignored, current) -> {
            int failureCount = current == null || current.lastFailure().isBefore(staleBefore)
                    ? 1
                    : current.consecutiveFailures() + 1;
            Instant blockedUntil = failureCount < FAILURE_THRESHOLD
                    ? now
                    : now.plus(backoffFor(failureCount));
            return new AttemptState(failureCount, blockedUntil, now);
        });
        cleanupStaleAttempts(staleBefore);
    }

    /**
     * Clears all consecutive failures after a successful password login.
     *
     * @param email email belonging to the authenticated account
     */
    public void recordSuccess(String email) {
        attempts.remove(keyFor(email));
    }

    /**
     * Calculates the backoff for a failure count, doubling from 30 seconds up to 15 minutes.
     *
     * @param failureCount consecutive failure count including the latest attempt
     * @return bounded exponential retry delay
     */
    private Duration backoffFor(int failureCount) {
        int exponent = Math.min(failureCount - FAILURE_THRESHOLD, 5);
        Duration candidate = INITIAL_BACKOFF.multipliedBy(1L << exponent);
        return candidate.compareTo(MAXIMUM_BACKOFF) > 0 ? MAXIMUM_BACKOFF : candidate;
    }

    /**
     * Periodically removes inactive account keys so arbitrary email input cannot grow memory forever.
     *
     * @param staleBefore exclusive cutoff for retained failure entries
     */
    private void cleanupStaleAttempts(Instant staleBefore) {
        if (recordedFailures.incrementAndGet() % CLEANUP_INTERVAL != 0) {
            return;
        }
        attempts.entrySet().removeIf(entry -> entry.getValue().lastFailure().isBefore(staleBefore));
    }

    /**
     * Produces the case-insensitive account key required by the login policy.
     *
     * @param email email supplied to the login endpoint
     * @return lower-cased email key
     */
    private String keyFor(String email) {
        return Objects.requireNonNull(email, "email").toLowerCase(Locale.ROOT);
    }

    private record AttemptState(int consecutiveFailures, Instant blockedUntil, Instant lastFailure) {
    }
}
