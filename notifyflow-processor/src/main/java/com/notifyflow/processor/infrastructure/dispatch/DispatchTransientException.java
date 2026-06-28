package com.notifyflow.processor.infrastructure.dispatch;

public class DispatchTransientException extends RuntimeException {

    public DispatchTransientException(String message) {
        super(message);
    }

    public DispatchTransientException(String message, Throwable cause) {
        super(message, cause);
    }
}
