package com.elysium.model;

import java.util.Objects;

public final class StringValue implements Value {

    private final String value;

    public StringValue(String value) {
        this.value = Objects.requireNonNull(value, "Value cannot be null");
    }

    public String getValue() {
        return value;
    }
}