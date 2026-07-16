package com.souqsayarat.auth.infrastructure.notification;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.souqsayarat.auth.VerificationPurpose;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;

class LoggingCodeSenderTests {

    /**
     * Verifies that the development sender writes the destination, purpose, and code to the log.
     */
    @Test
    void writesCodeToApplicationLog() {
        Logger logger = (Logger) LoggerFactory.getLogger(LoggingCodeSender.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            new LoggingCodeSender().send("dealer@example.com", "123456", VerificationPurpose.PASSWORD_RESET);
        } finally {
            logger.detachAppender(appender);
        }

        assertThat(appender.list)
                .anySatisfy(event -> assertThat(event.getFormattedMessage())
                        .contains("dealer@example.com")
                        .contains("password reset")
                        .contains("123456"));
    }
}
