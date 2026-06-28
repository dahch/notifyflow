package com.notifyflow.common.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.UUID;

public record TenantId(@JsonValue UUID value) {

    public TenantId {
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
    }

    @JsonCreator
    public static TenantId fromString(String uuid) {
        if (uuid == null) {
            throw new IllegalArgumentException("uuid must not be null");
        }
        return new TenantId(UUID.fromString(uuid));
    }

    public static TenantId random() {
        return new TenantId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
