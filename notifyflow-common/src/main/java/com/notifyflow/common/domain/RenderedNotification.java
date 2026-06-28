package com.notifyflow.common.domain;

import java.util.Map;

public record RenderedNotification(
        String recipient,
        String subject,
        String body,
        ChannelType channelType,
        Map<String, Object> channelConfig,
        TenantId tenantId,
        String eventId,
        String traceId
) {

    public RenderedNotification {
        if (body == null) {
            throw new IllegalArgumentException("body must not be null");
        }
        if (channelType == null) {
            throw new IllegalArgumentException("channelType must not be null");
        }
        if (channelConfig == null) {
            throw new IllegalArgumentException("channelConfig must not be null");
        }
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId must not be null");
        }
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId must not be blank");
        }
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be blank");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String recipient;
        private String subject;
        private String body;
        private ChannelType channelType;
        private Map<String, Object> channelConfig;
        private TenantId tenantId;
        private String eventId;
        private String traceId;

        private Builder() {}

        public Builder recipient(String recipient) { this.recipient = recipient; return this; }
        public Builder subject(String subject) { this.subject = subject; return this; }
        public Builder body(String body) { this.body = body; return this; }
        public Builder channelType(ChannelType channelType) { this.channelType = channelType; return this; }
        public Builder channelConfig(Map<String, Object> channelConfig) { this.channelConfig = channelConfig; return this; }
        public Builder tenantId(TenantId tenantId) { this.tenantId = tenantId; return this; }
        public Builder eventId(String eventId) { this.eventId = eventId; return this; }
        public Builder traceId(String traceId) { this.traceId = traceId; return this; }

        public RenderedNotification build() {
            return new RenderedNotification(recipient, subject, body, channelType, channelConfig, tenantId, eventId, traceId);
        }
    }
}
