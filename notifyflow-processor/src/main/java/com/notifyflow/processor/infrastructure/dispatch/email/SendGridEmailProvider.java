package com.notifyflow.processor.infrastructure.dispatch.email;

import com.notifyflow.common.security.ConfigEncryptionService;
import com.notifyflow.processor.domain.dispatch.EmailMessage;
import com.notifyflow.processor.domain.dispatch.EmailResult;
import com.sendgrid.Method;
import com.sendgrid.Request;
import com.sendgrid.Response;
import com.sendgrid.SendGrid;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class SendGridEmailProvider implements EmailProvider {

    private static final Logger log = LoggerFactory.getLogger(SendGridEmailProvider.class);

    @Override
    public String name() {
        return "sendgrid";
    }

    @Override
    public EmailResult send(EmailMessage message, Map<String, Object> config) {
        String apiKey = (String) config.get("apiKey");
        if (apiKey == null || apiKey.isBlank()) {
            return EmailResult.failed("SendGrid API key not configured");
        }

        try {
            Email from = new Email(message.from(), message.fromName());
            Email to = new Email(message.to());
            Content content = new Content(
                    message.html() ? "text/html" : "text/plain",
                    message.body()
            );
            Mail mail = new Mail(from, message.subject(), to, content);

            SendGrid sg = new SendGrid(apiKey);
            Request request = new Request();
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());

            Response response = sg.api(request);

            if (response.getStatusCode() >= 200 && response.getStatusCode() < 300) {
                log.info("SendGrid email sent — to={} status={}", maskEmail(message.to()), response.getStatusCode());
                return EmailResult.sent(response.getHeaders().getOrDefault("X-Message-Id", null));
            }

            log.warn("SendGrid rejected — to={} status={} body={}",
                    maskEmail(message.to()), response.getStatusCode(), response.getBody());
            return response.getStatusCode() >= 500
                    ? EmailResult.failed("SendGrid 5xx: " + response.getStatusCode())
                    : EmailResult.failed("SendGrid 4xx: " + response.getStatusCode());

        } catch (Exception e) {
            log.error("SendGrid send error — to={}", maskEmail(message.to()), e);
            return EmailResult.failed("SendGrid error: " + e.getMessage());
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "****";
        int at = email.indexOf('@');
        return email.charAt(0) + "****@" + email.substring(at + 1);
    }
}
