package com.notifyflow.processor.infrastructure.dispatch;

public class DispatchPermanentException extends RuntimeException {

    public DispatchPermanentException(String message) {
        super(message);
    }

    public DispatchPermanentException(String message, Throwable cause) {
        super(message, cause);
    }
}
