package com.souqsayarat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        Duration window,
        int authenticationRequests,
        int uploadRequests,
        int messageRequests,
        int writeRequests
) {

    /**
     * Validates configured rate-limit windows and request budgets during property binding.
     */
    public RateLimitProperties {
        if (window == null || window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("Rate-limit window must be positive");
        }
        if (authenticationRequests <= 0 || uploadRequests <= 0 || messageRequests <= 0 || writeRequests <= 0) {
            throw new IllegalArgumentException("Rate-limit request budgets must be positive");
        }
    }
}
