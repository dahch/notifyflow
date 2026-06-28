package com.notifyflow.processor.infrastructure.dispatch.email;

import com.notifyflow.common.security.ConfigEncryptionService;
import com.notifyflow.processor.domain.dispatch.EmailMessage;
import com.notifyflow.processor.domain.dispatch.EmailResult;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class SmtpEmailProvider implements EmailProvider {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailProvider.class);

    private final JavaMailSender mailSender;

    public SmtpEmailProvider(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public String name() {
        return "smtp";
    }

    @Override
    public EmailResult send(EmailMessage message, Map<String, Object> config) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true);
            helper.setTo(message.to());
            helper.setFrom(message.from());
            helper.setSubject(message.subject());
            helper.setText(message.body(), message.html());

            mailSender.send(mimeMessage);

            log.info("SMTP email sent — to={} subject={}", maskEmail(message.to()), message.subject());
            return EmailResult.sent(null);

        } catch (Exception e) {
            log.warn("SMTP send failed — to={}", maskEmail(message.to()), e);
            return EmailResult.failed("SMTP error: " + e.getMessage());
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "****";
        int at = email.indexOf('@');
        return email.charAt(0) + "****@" + email.substring(at + 1);
    }
}
