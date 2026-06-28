package com.notifyflow.processor.domain.dispatch;

public record EmailMessage(
        String to,
        String from,
        String fromName,
        String subject,
        String body,
        boolean html
) {

    public EmailMessage {
        if (to == null || to.isBlank()) throw new IllegalArgumentException("to must not be blank");
        if (from == null || from.isBlank()) throw new IllegalArgumentException("from must not be blank");
        if (subject == null) throw new IllegalArgumentException("subject must not be null");
        if (body == null) throw new IllegalArgumentException("body must not be null");
    }
}
