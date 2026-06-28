package com.notifyflow.api.application;

import java.util.UUID;

public class NotificationNotFoundOrNotReplayableException extends RuntimeException {

    public NotificationNotFoundOrNotReplayableException(UUID notificationId) {
        super("Notification not found or not in replayable state: " + notificationId);
    }
}
