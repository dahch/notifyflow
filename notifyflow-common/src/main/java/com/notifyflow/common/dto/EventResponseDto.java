package com.notifyflow.common.dto;

public record EventResponseDto(
        String eventId,
        String status,
        String traceId
) {

    public EventResponseDto {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId must not be blank");
        }
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("status must not be blank");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String eventId;
        private String status;
        private String traceId;

        private Builder() {
        }

        public Builder eventId(String eventId) {
            this.eventId = eventId;
            return this;
        }

        public Builder status(String status) {
            this.status = status;
            return this;
        }

        public Builder traceId(String traceId) {
            this.traceId = traceId;
            return this;
        }

        public EventResponseDto build() {
            return new EventResponseDto(eventId, status, traceId);
        }
    }
}
