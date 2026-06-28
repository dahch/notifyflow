package com.notifyflow.common.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Operator {
    EQ,
    NEQ,
    GT,
    GTE,
    LT,
    LTE,
    IN,
    NOT_IN,
    CONTAINS,
    IS_NULL,
    IS_NOT_NULL;

    @JsonCreator
    public static Operator fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("operator value must not be null");
        }
        return valueOf(value.toUpperCase());
    }

    @JsonValue
    public String toValue() {
        return name();
    }
}
