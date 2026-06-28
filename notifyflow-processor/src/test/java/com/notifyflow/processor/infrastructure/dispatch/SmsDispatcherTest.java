package com.notifyflow.processor.infrastructure.dispatch;

import com.notifyflow.common.domain.ChannelType;
import com.notifyflow.common.domain.DispatchResult;
import com.notifyflow.common.domain.NotificationStatus;
import com.notifyflow.common.domain.RenderedNotification;
import com.notifyflow.common.domain.TenantId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SmsDispatcher")
class SmsDispatcherTest {

    private static final TenantId TENANT = new TenantId(UUID.randomUUID());

    private final SmsDispatcher dispatcher = new SmsDispatcher();

    @Nested
    @DisplayName("supports")
    class Supports {

        @Test
        @DisplayName("returns SMS")
        void returnsSms() {
            assertThat(dispatcher.supports()).isEqualTo(ChannelType.SMS);
        }
    }

    @Nested
    @DisplayName("dispatch — config validation")
    class ConfigValidation {

        @Test
        @DisplayName("missing accountSid → permanent FAILED")
        void missingAccountSid() {
            RenderedNotification notification = RenderedNotification.builder()
                    .body("Hello SMS")
                    .recipient("+34600000000")
                    .channelType(ChannelType.SMS)
                    .channelConfig(Map.of("authToken", "tok", "fromNumber", "+34600000001"))
                    .tenantId(TENANT)
                    .eventId("evt_sms")
                    .traceId("trace_sms")
                    .build();

            DispatchResult result = dispatcher.dispatch(notification);

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.FAILED);
        }

        @Test
        @DisplayName("missing recipient → permanent FAILED")
        void missingRecipient() {
            RenderedNotification notification = RenderedNotification.builder()
                    .body("Hello SMS")
                    .channelType(ChannelType.SMS)
                    .channelConfig(Map.of(
                            "accountSid", "ACxxx",
                            "authToken", "tok",
                            "fromNumber", "+34600000001"))
                    .tenantId(TENANT)
                    .eventId("evt_sms")
                    .traceId("trace_sms")
                    .build();

            DispatchResult result = dispatcher.dispatch(notification);

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.FAILED);
        }
    }
}
