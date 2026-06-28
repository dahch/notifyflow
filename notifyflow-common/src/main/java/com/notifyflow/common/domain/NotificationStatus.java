package com.notifyflow.common.domain;

public enum NotificationStatus {
    PENDING,
    SENT,
    FAILED,
    RETRYING,
    SCHEDULED,
    DUPLICATE,
    DLQ
}
