package com.notifyflow.processor.infrastructure.dispatch;

import com.notifyflow.common.domain.ChannelType;
import com.notifyflow.common.domain.DispatchResult;
import com.notifyflow.common.domain.RenderedNotification;
import com.notifyflow.processor.domain.dispatch.EmailMessage;
import com.notifyflow.processor.domain.dispatch.EmailResult;
import com.notifyflow.processor.infrastructure.dispatch.email.EmailProvider;
import com.notifyflow.processor.infrastructure.dispatch.email.EmailProviderRegistry;
import com.notifyflow.processor.infrastructure.dispatch.email.UnsupportedEmailProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class EmailDispatcher implements ChannelDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EmailDispatcher.class);

    private final EmailProviderRegistry providerRegistry;

    public EmailDispatcher(EmailProviderRegistry providerRegistry) {
        this.providerRegistry = providerRegistry;
    }

    @Override
    public ChannelType supports() {
        return ChannelType.EMAIL;
    }

    @Override
    public DispatchResult dispatch(RenderedNotification notification) {
        MDC.put("traceId", notification.traceId());
        MDC.put("eventId", notification.eventId());

        Map<String, Object> config = notification.channelConfig();
        String providerName = (String) config.getOrDefault("provider", "smtp");

        try {
            EmailProvider provider = providerRegistry.get(providerName);

            EmailMessage emailMessage = new EmailMessage(
                    notification.recipient() != null ? notification.recipient() : "no-reply@notifyflow.local",
                    (String) config.getOrDefault("fromEmail", "no-reply@notifyflow.local"),
                    (String) config.get("fromName"),
                    notification.subject() != null ? notification.subject() : "Notification",
                    notification.body(),
                    false
            );

            long start = System.currentTimeMillis();
            EmailResult result = provider.send(emailMessage, config);
            long durationMs = System.currentTimeMillis() - start;

            if (result.success()) {
                log.info("EMAIL sent — provider={} messageId={} durationMs={}",
                        providerName, result.messageId(), durationMs);
                return DispatchResult.sent(result.messageId(), durationMs);
            }

            log.warn("EMAIL failed — provider={} error={}", providerName, result.errorMessage());
            return DispatchResult.transientFailure(result.errorMessage());

        } catch (UnsupportedEmailProviderException e) {
            log.error("EMAIL unsupported provider — {}", providerName);
            return DispatchResult.permanentFailure(e.getMessage());

        } catch (Exception e) {
            log.error("EMAIL dispatch error — provider={}", providerName, e);
            return DispatchResult.transientFailure(e.getMessage());

        } finally {
            MDC.remove("traceId");
            MDC.remove("eventId");
        }
    }
}
