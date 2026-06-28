package com.notifyflow.common.domain;

public record DispatchResult(
        boolean success,
        NotificationStatus status,
        String messageId,
        String errorMessage,
        long durationMs
) {

    public static DispatchResult sent(String messageId, long durationMs) {
        return new DispatchResult(true, NotificationStatus.SENT, messageId, null, durationMs);
    }

    public static DispatchResult failed(String errorMessage, boolean isTransient) {
        return new DispatchResult(false,
                isTransient ? NotificationStatus.RETRYING : NotificationStatus.FAILED,
                null, errorMessage, 0);
    }

    public static DispatchResult transientFailure(String errorMessage) {
        return failed(errorMessage, true);
    }

    public static DispatchResult permanentFailure(String errorMessage) {
        return failed(errorMessage, false);
    }
}
