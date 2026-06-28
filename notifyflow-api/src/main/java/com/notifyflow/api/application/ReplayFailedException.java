package com.notifyflow.api.application;

import java.util.UUID;

public class ReplayFailedException extends RuntimeException {

    public ReplayFailedException(UUID notificationId, Throwable cause) {
        super("Failed to replay notification: " + notificationId, cause);
    }
}
