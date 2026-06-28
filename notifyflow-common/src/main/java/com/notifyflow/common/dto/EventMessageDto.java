package com.notifyflow.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;
import java.util.Map;

public record EventMessageDto(
        @NotBlank
        @Pattern(regexp = "^[a-z][a-z0-9]*\\.[a-z][a-z0-9._]*$")
        String eventType,

        @NotBlank
        String eventId,

        @NotNull
        Instant occurredAt,

        @NotNull
        Map<String, Object> payload
) {

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String eventType;
        private String eventId;
        private Instant occurredAt;
        private Map<String, Object> payload;

        private Builder() {
        }

        public Builder eventType(String eventType) {
            this.eventType = eventType;
            return this;
        }

        public Builder eventId(String eventId) {
            this.eventId = eventId;
            return this;
        }

        public Builder occurredAt(Instant occurredAt) {
            this.occurredAt = occurredAt;
            return this;
        }

        public Builder payload(Map<String, Object> payload) {
            this.payload = payload;
            return this;
        }

        public EventMessageDto build() {
            return new EventMessageDto(eventType, eventId, occurredAt, payload);
        }
    }
}
