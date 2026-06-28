package com.notifyflow.common.domain;

import java.time.Instant;
import java.util.Map;

public record DomainEventEnvelope(
        String eventId,
        String eventType,
        TenantId tenantId,
        String traceId,
        Instant occurredAt,
        Instant receivedAt,
        String sourcePlatform,
        Map<String, Object> payload,
        Map<String, Object> rawPayload
) {

    public DomainEventEnvelope {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId must not be blank");
        }
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId must not be null");
        }
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be blank");
        }
        if (occurredAt == null) {
            throw new IllegalArgumentException("occurredAt must not be null");
        }
        if (receivedAt == null) {
            throw new IllegalArgumentException("receivedAt must not be null");
        }
        if (payload == null) {
            throw new IllegalArgumentException("payload must not be null");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String eventId;
        private String eventType;
        private TenantId tenantId;
        private String traceId;
        private Instant occurredAt;
        private Instant receivedAt;
        private String sourcePlatform;
        private Map<String, Object> payload;
        private Map<String, Object> rawPayload;

        private Builder() {
        }

        public Builder eventId(String eventId) {
            this.eventId = eventId;
            return this;
        }

        public Builder eventType(String eventType) {
            this.eventType = eventType;
            return this;
        }

        public Builder tenantId(TenantId tenantId) {
            this.tenantId = tenantId;
            return this;
        }

        public Builder traceId(String traceId) {
            this.traceId = traceId;
            return this;
        }

        public Builder occurredAt(Instant occurredAt) {
            this.occurredAt = occurredAt;
            return this;
        }

        public Builder receivedAt(Instant receivedAt) {
            this.receivedAt = receivedAt;
            return this;
        }

        public Builder sourcePlatform(String sourcePlatform) {
            this.sourcePlatform = sourcePlatform;
            return this;
        }

        public Builder payload(Map<String, Object> payload) {
            this.payload = payload;
            return this;
        }

        public Builder rawPayload(Map<String, Object> rawPayload) {
            this.rawPayload = rawPayload;
            return this;
        }

        public DomainEventEnvelope build() {
            return new DomainEventEnvelope(
                    eventId,
                    eventType,
                    tenantId,
                    traceId,
                    occurredAt,
                    receivedAt,
                    sourcePlatform,
                    payload,
                    rawPayload
            );
        }
    }
}
