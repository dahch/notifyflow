package com.notifyflow.processor.infrastructure.dispatch;

import com.notifyflow.common.domain.ChannelType;
import com.notifyflow.common.domain.DispatchResult;
import com.notifyflow.common.domain.RenderedNotification;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class SmsDispatcher implements ChannelDispatcher {

    private static final Logger log = LoggerFactory.getLogger(SmsDispatcher.class);

    @Override
    public ChannelType supports() {
        return ChannelType.SMS;
    }

    @Override
    public DispatchResult dispatch(RenderedNotification notification) {
        MDC.put("traceId", notification.traceId());
        MDC.put("eventId", notification.eventId());

        Map<String, Object> config = notification.channelConfig();
        String accountSid = (String) config.get("accountSid");
        String authToken = (String) config.get("authToken");
        String fromNumber = (String) config.get("fromNumber");

        if (accountSid == null || authToken == null || fromNumber == null) {
            return DispatchResult.permanentFailure("SMS config incomplete");
        }

        long start = System.currentTimeMillis();

        try {
            Twilio.init(accountSid, authToken);

            String to = notification.recipient();
            if (to == null || to.isBlank()) {
                return DispatchResult.permanentFailure("SMS recipient not specified");
            }

            Message twilioMessage = Message.creator(
                    new PhoneNumber(to),
                    new PhoneNumber(fromNumber),
                    notification.body()
            ).create();

            long durationMs = System.currentTimeMillis() - start;

            log.info("SMS sent — sid={} to={} durationMs={}",
                    twilioMessage.getSid(), maskPhoneNumber(to), durationMs);
            return DispatchResult.sent(twilioMessage.getSid(), durationMs);

        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - start;
            log.error("SMS failed — to={}", maskPhoneNumber(notification.recipient()), e);
            return DispatchResult.transientFailure("SMS error: " + e.getMessage());

        } finally {
            MDC.remove("traceId");
            MDC.remove("eventId");
        }
    }

    private String maskPhoneNumber(String phone) {
        if (phone == null || phone.length() <= 4) return "****";
        return "****" + phone.substring(phone.length() - 4);
    }
}
