package com.notifyflow.processor.infrastructure.dispatch.email;

public class UnsupportedEmailProviderException extends RuntimeException {

    public UnsupportedEmailProviderException(String providerName) {
        super("No email provider registered for: " + providerName);
    }
}
