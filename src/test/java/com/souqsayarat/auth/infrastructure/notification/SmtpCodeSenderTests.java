package com.souqsayarat.auth.infrastructure.notification;

import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SmtpCodeSenderTests {

    /**
     * Verifies that the SMTP adapter emails the code with the configured sender and purpose wording.
     */
    @Test
    void sendsCodeEmailWithPurposeWording() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        SmtpCodeSender sender = new SmtpCodeSender(mailSender, properties(), "smtp.example.com");

        sender.send("dealer@example.com", "654321", VerificationPurpose.PASSWORD_RESET);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getFrom()).isEqualTo("no-reply@souqsayarat.example");
        assertThat(message.getTo()).containsExactly("dealer@example.com");
        assertThat(message.getSubject()).contains("password reset");
        assertThat(message.getText()).contains("654321");
    }

    /**
     * Verifies that mail-server failures surface as a client-safe service-unavailable error.
     */
    @Test
    void translatesMailFailureToServiceUnavailable() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        doThrow(new MailSendException("connection refused"))
                .when(mailSender).send(any(SimpleMailMessage.class));
        SmtpCodeSender sender = new SmtpCodeSender(mailSender, properties(), "smtp.example.com");

        assertThatThrownBy(() -> sender.send("dealer@example.com", "654321", VerificationPurpose.EMAIL_VERIFICATION))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.SERVICE_UNAVAILABLE);
                    assertThat(exception.getMessage()).doesNotContain("connection refused");
                });
    }

    /**
     * Verifies that the adapter refuses to start without a configured sender address.
     */
    @Test
    void requiresConfiguredFromAddress() {
        JavaMailSender mailSender = mock(JavaMailSender.class);

        assertThatThrownBy(() -> new SmtpCodeSender(
                mailSender, new NotificationProperties("smtp", " ", 6), "smtp.example.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("notification.from");
    }

    /**
     * Verifies that SMTP delivery fails fast when no mail server host is configured.
     */
    @Test
    void requiresConfiguredMailHost() {
        JavaMailSender mailSender = mock(JavaMailSender.class);

        assertThatThrownBy(() -> new SmtpCodeSender(mailSender, properties(), " "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("spring.mail.host");
    }

    /**
     * Creates SMTP delivery settings with a configured sender address for tests.
     *
     * @return notification settings fixture
     */
    private NotificationProperties properties() {
        return new NotificationProperties("smtp", "no-reply@souqsayarat.example", 6);
    }
}
