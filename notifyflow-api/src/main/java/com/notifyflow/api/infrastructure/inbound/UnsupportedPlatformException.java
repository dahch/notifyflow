package com.notifyflow.api.infrastructure.inbound;

public class UnsupportedPlatformException extends RuntimeException {

    public UnsupportedPlatformException(String platform) {
        super("No inbound adapter registered for platform: " + platform);
    }
}
