package com.notifyflow.processor.infrastructure.dispatch.email;

import com.notifyflow.processor.domain.dispatch.EmailMessage;
import com.notifyflow.processor.domain.dispatch.EmailResult;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("SmtpEmailProvider")
@ExtendWith(MockitoExtension.class)
class SmtpEmailProviderTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private MimeMessage mimeMessage;

    @Nested
    @DisplayName("name")
    class Name {

        @Test
        @DisplayName("returns 'smtp'")
        void returnsSmtp() {
            SmtpEmailProvider provider = new SmtpEmailProvider(mailSender);
            assertThat(provider.name()).isEqualTo("smtp");
        }
    }

    @Nested
    @DisplayName("send — success")
    class SendSuccess {

        @Test
        @DisplayName("sends email via JavaMailSender")
        void sendsEmailViaMailSender() {
            SmtpEmailProvider provider = new SmtpEmailProvider(mailSender);
            when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

            EmailMessage message = new EmailMessage("user@test.com", "no-reply@test.com",
                    "TestApp", "Subject", "Body", false);
            EmailResult result = provider.send(message, Map.of());

            assertThat(result.success()).isTrue();
            verify(mailSender).send(any(MimeMessage.class));
        }
    }

    @Nested
    @DisplayName("send — failure")
    class SendFailure {

        @Test
        @DisplayName("returns failed result on mail exception")
        void returnsFailedOnException() {
            SmtpEmailProvider provider = new SmtpEmailProvider(mailSender);
            when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
            doThrow(new RuntimeException("Connection refused")).when(mailSender).send(any(MimeMessage.class));

            EmailMessage message = new EmailMessage("user@test.com", "no-reply@test.com",
                    "Test", "Subject", "Body", false);
            EmailResult result = provider.send(message, Map.of());

            assertThat(result.success()).isFalse();
            assertThat(result.errorMessage()).contains("Connection refused");
        }
    }
}
