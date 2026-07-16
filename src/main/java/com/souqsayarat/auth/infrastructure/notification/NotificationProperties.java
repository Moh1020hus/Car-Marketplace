package com.souqsayarat.auth.infrastructure.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(
        String channel,
        String from,
        int codeLength
) {

    /**
     * Validates verification-code delivery settings during application configuration binding.
     */
    public NotificationProperties {
        if (channel == null || channel.isBlank()) {
            throw new IllegalArgumentException("Notification channel must not be blank");
        }
        if (codeLength < 4 || codeLength > 10) {
            throw new IllegalArgumentException("Verification code length must be between 4 and 10 digits");
        }
    }
}
