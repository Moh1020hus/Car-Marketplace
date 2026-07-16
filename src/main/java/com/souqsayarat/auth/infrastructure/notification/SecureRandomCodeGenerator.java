package com.souqsayarat.auth.infrastructure.notification;

import com.souqsayarat.auth.application.port.CodeGenerator;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class SecureRandomCodeGenerator implements CodeGenerator {

    private final SecureRandom random = new SecureRandom();
    private final NotificationProperties properties;

    /**
     * Creates the generator with the configured code length.
     *
     * @param properties verification-code delivery settings
     */
    public SecureRandomCodeGenerator(NotificationProperties properties) {
        this.properties = properties;
    }

    /**
     * Generates a numeric one-time code using a cryptographically strong random source.
     *
     * @return numeric code of the configured length, including leading zeros
     */
    @Override
    public String generate() {
        StringBuilder code = new StringBuilder(properties.codeLength());
        for (int i = 0; i < properties.codeLength(); i++) {
            code.append(random.nextInt(10));
        }
        return code.toString();
    }
}
