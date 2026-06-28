package com.notifyflow.processor.domain.dispatch;

public record EmailResult(
        boolean success,
        String messageId,
        String errorMessage
) {

    public static EmailResult sent(String messageId) {
        return new EmailResult(true, messageId, null);
    }

    public static EmailResult failed(String errorMessage) {
        return new EmailResult(false, null, errorMessage);
    }
}
