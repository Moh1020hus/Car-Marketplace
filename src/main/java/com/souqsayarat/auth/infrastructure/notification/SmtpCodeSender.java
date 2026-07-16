package com.souqsayarat.auth.infrastructure.notification;

import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.auth.application.port.VerificationCodeSender;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
@ConditionalOnProperty(name = "notification.channel", havingValue = "smtp")
public class SmtpCodeSender implements VerificationCodeSender {

    private final JavaMailSender mailSender;
    private final NotificationProperties properties;

    /**
     * Creates the SMTP adapter and fails fast when no sender address is configured.
     *
     * @param mailSender Spring mail sender configured from {@code spring.mail.*} properties
     * @param properties verification-code delivery settings
     * @param mailHost configured SMTP server host
     */
    public SmtpCodeSender(JavaMailSender mailSender, NotificationProperties properties,
                          @Value("${spring.mail.host:}") String mailHost) {
        if (properties.from() == null || properties.from().isBlank()) {
            throw new IllegalStateException(
                    "notification.from must be set when notification.channel=smtp");
        }
        if (mailHost == null || mailHost.isBlank()) {
            throw new IllegalStateException(
                    "spring.mail.host must be set when notification.channel=smtp");
        }
        this.mailSender = mailSender;
        this.properties = properties;
    }

    /**
     * Emails the verification code to the destination address.
     *
     * @param destination recipient email address
     * @param code one-time verification code
     * @param purpose flow the code belongs to, used for the subject and body wording
     * @throws ApplicationException when the mail server rejects or fails the delivery
     */
    @Override
    public void send(String destination, String code, VerificationPurpose purpose) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(destination);
        message.setSubject("Souq Sayarat %s code".formatted(purpose.description()));
        message.setText("""
                Your %s code is: %s

                The code expires shortly. If you did not request it, you can ignore this message.
                """.formatted(purpose.description().toLowerCase(Locale.ROOT), code));

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new ApplicationException(ErrorType.SERVICE_UNAVAILABLE,
                    "Could not deliver the verification code; try again later");
        }
    }
}
