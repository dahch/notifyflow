package com.notifyflow.api.infrastructure.inbound;

public class NormalizationException extends RuntimeException {

    public NormalizationException(String platform, Throwable cause) {
        super("Failed to normalize webhook payload for platform: " + platform, cause);
    }
}
