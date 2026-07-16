package com.souqsayarat.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("prod")
public class ProductionConfigurationValidator {

    private final String databasePassword;
    private final String jwtSecret;
    private final String storageAccessKey;
    private final String storageSecretKey;
    private final String corsOriginPatterns;
    private final String notificationChannel;

    /**
     * Creates the production validator from fully resolved application configuration.
     *
     * @param databasePassword configured database password
     * @param jwtSecret configured JWT signing secret
     * @param storageAccessKey configured object-storage access key
     * @param storageSecretKey configured object-storage secret key
     * @param corsOriginPatterns configured browser origin patterns
     * @param notificationChannel configured verification-code delivery channel
     */
    public ProductionConfigurationValidator(
            @Value("${spring.datasource.password}") String databasePassword,
            @Value("${jwt.secret}") String jwtSecret,
            @Value("${storage.s3.access-key}") String storageAccessKey,
            @Value("${storage.s3.secret-key}") String storageSecretKey,
            @Value("${app.cors.allowed-origin-patterns}") String corsOriginPatterns,
            @Value("${notification.channel}") String notificationChannel) {
        this.databasePassword = databasePassword;
        this.jwtSecret = jwtSecret;
        this.storageAccessKey = storageAccessKey;
        this.storageSecretKey = storageSecretKey;
        this.corsOriginPatterns = corsOriginPatterns;
        this.notificationChannel = notificationChannel;
    }

    /**
     * Fails production startup when local defaults or unsafe cross-origin settings remain configured.
     */
    @PostConstruct
    void validate() {
        List<String> failures = new ArrayList<>();
        requireSecret(databasePassword, "change-me", 12, "spring.datasource.password", failures);
        requireSecret(jwtSecret, "change-me-to-a-random", 32, "jwt.secret", failures);
        requireSecret(storageAccessKey, "souq-sayarat", 8, "storage.s3.access-key", failures);
        requireSecret(storageSecretKey, "change-me-minio-secret", 16, "storage.s3.secret-key", failures);

        if (corsOriginPatterns == null || corsOriginPatterns.isBlank()
                || corsOriginPatterns.contains("localhost")
                || corsOriginPatterns.contains("127.0.0.1")
                || corsOriginPatterns.trim().equals("*")) {
            failures.add("app.cors.allowed-origin-patterns must contain only deployed HTTPS origins");
        }
        if (notificationChannel == null || notificationChannel.isBlank()
                || notificationChannel.trim().equals("log")) {
            failures.add("notification.channel must use a real delivery channel "
                    + "(the 'log' channel writes verification codes to the application log)");
        }
        if (!failures.isEmpty()) {
            throw new IllegalStateException("Unsafe production configuration: " + String.join("; ", failures));
        }
    }

    /**
     * Adds a validation failure when a required production secret is blank, short, or still a local default.
     *
     * @param value resolved secret value
     * @param forbiddenPrefix local default value or prefix
     * @param minimumLength minimum accepted length
     * @param propertyName configuration property name
     * @param failures accumulated validation failures
     */
    private void requireSecret(String value, String forbiddenPrefix, int minimumLength,
                               String propertyName, List<String> failures) {
        if (value == null || value.isBlank() || value.length() < minimumLength
                || value.startsWith(forbiddenPrefix)) {
            failures.add(propertyName + " must be replaced with a production value");
        }
    }
}
