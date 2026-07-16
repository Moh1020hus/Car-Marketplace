package com.souqsayarat.auth.infrastructure.notification;

import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.auth.application.port.VerificationCodeSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "notification.channel", havingValue = "log", matchIfMissing = true)
public class LoggingCodeSender implements VerificationCodeSender {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingCodeSender.class);

    /**
     * Creates the development-only sender and warns that codes will appear in the log.
     */
    public LoggingCodeSender() {
        LOGGER.warn("Verification codes are written to the application log; "
                + "configure notification.channel=smtp before deploying");
    }

    /**
     * Writes the verification code to the application log instead of delivering it.
     *
     * @param destination email address or phone number the code is addressed to
     * @param code one-time verification code
     * @param purpose flow the code belongs to
     */
    @Override
    public void send(String destination, String code, VerificationPurpose purpose) {
        LOGGER.info("Verification code for {} ({}): {}", destination, purpose.description(), code);
    }
}
