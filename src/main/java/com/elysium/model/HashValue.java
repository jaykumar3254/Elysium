
package com.elysium.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class HashValue implements Value {

    private final Map<String, String> values = new LinkedHashMap<>();

    public synchronized boolean put(String field, String value) {
        Objects.requireNonNull(field, "Field cannot be null");
        Objects.requireNonNull(value, "Value cannot be null");

        return values.put(field, value) == null;
    }

    public synchronized String get(String field) {
        return values.get(field);
    }

    public synchronized boolean remove(String field) {
        return values.remove(field) != null;
    }

    public synchronized Map<String, String> entries() {
        return Collections.unmodifiableMap(
                new LinkedHashMap<>(values)
        );
    }

    public synchronized int size() {
        return values.size();
    }
}
