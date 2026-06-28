package com.notifyflow.processor.infrastructure.dispatch.email;

import com.notifyflow.processor.domain.dispatch.EmailMessage;
import com.notifyflow.processor.domain.dispatch.EmailResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.Body;
import software.amazon.awssdk.services.ses.model.Content;
import software.amazon.awssdk.services.ses.model.Destination;
import software.amazon.awssdk.services.ses.model.Message;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;
import software.amazon.awssdk.services.ses.model.SendEmailResponse;
import software.amazon.awssdk.services.ses.model.SesException;

import java.util.Map;

@Component
public class SesEmailProvider implements EmailProvider {

    private static final Logger log = LoggerFactory.getLogger(SesEmailProvider.class);

    @Override
    public String name() {
        return "ses";
    }

    @Override
    public EmailResult send(EmailMessage message, Map<String, Object> config) {
        String region = (String) config.getOrDefault("region", "us-east-1");

        try (SesClient sesClient = SesClient.builder()
                .region(software.amazon.awssdk.regions.Region.of(region))
                .build()) {

            Content subjectContent = Content.builder()
                    .data(message.subject())
                    .build();

            Content bodyContent = Content.builder()
                    .data(message.body())
                    .build();

            Body emailBody = message.html()
                    ? Body.builder().html(bodyContent).build()
                    : Body.builder().text(bodyContent).build();

            Message msg = Message.builder()
                    .subject(subjectContent)
                    .body(emailBody)
                    .build();

            SendEmailRequest request = SendEmailRequest.builder()
                    .source(message.fromName() != null
                            ? message.fromName() + " <" + message.from() + ">"
                            : message.from())
                    .destination(Destination.builder().toAddresses(message.to()).build())
                    .message(msg)
                    .build();

            SendEmailResponse response = sesClient.sendEmail(request);

            log.info("SES email sent — to={} messageId={}", maskEmail(message.to()), response.messageId());
            return EmailResult.sent(response.messageId());

        } catch (SesException e) {
            log.warn("SES send failed — to={} status={} error={}",
                    maskEmail(message.to()), e.statusCode(), e.awsErrorDetails().errorMessage());
            return e.statusCode() >= 500
                    ? EmailResult.failed("SES 5xx: " + e.awsErrorDetails().errorMessage())
                    : EmailResult.failed("SES 4xx: " + e.awsErrorDetails().errorMessage());

        } catch (Exception e) {
            log.error("SES send error — to={}", maskEmail(message.to()), e);
            return EmailResult.failed("SES error: " + e.getMessage());
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "****";
        int at = email.indexOf('@');
        return email.charAt(0) + "****@" + email.substring(at + 1);
    }
}
