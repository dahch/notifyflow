package com.notifyflow.api.infrastructure.inbound;

public class InvalidSignatureException extends RuntimeException {

    public InvalidSignatureException(String platform) {
        super("Invalid webhook signature for platform: " + platform);
    }
}
