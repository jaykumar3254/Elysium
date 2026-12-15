
package com.elysium.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public final class SetValue implements Value {

    private final Set<String> values = new LinkedHashSet<>();

    public synchronized boolean add(String value) {
        return values.add(
                Objects.requireNonNull(value, "Value cannot be null")
        );
    }

    public synchronized boolean remove(String value) {
        return values.remove(value);
    }

    public synchronized boolean contains(String value) {
        return values.contains(value);
    }

    public synchronized Set<String> members() {
        return Collections.unmodifiableSet(
                new LinkedHashSet<>(values)
        );
    }

    public synchronized int size() {
        return values.size();
    }
    @Override
    public synchronized long estimatedMemoryBytes() {
        long total = 0;

        for (String value : values) {
            total = Math.addExact(
                    total,
                    value.getBytes(
                            java.nio.charset.StandardCharsets.UTF_8).length
            );
        }

        return total;
    }
}
