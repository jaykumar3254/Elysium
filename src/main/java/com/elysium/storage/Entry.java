package com.elysium.storage;

import com.elysium.model.Value;

import java.util.Objects;

/**
 * Represents a stored key entry with optional expiration metadata.
 */
public final class Entry {

    private final Value value;
    private final long expiresAtMillis;

    public Entry(Value value) {
        this(value, 0L);
    }

    public Entry(Value value, long expiresAtMillis) {
        this.value = Objects.requireNonNull(value, "Value cannot be null");

        if (expiresAtMillis < 0) {
            throw new IllegalArgumentException(
                    "Expiration timestamp cannot be negative");
        }

        this.expiresAtMillis = expiresAtMillis;
    }

    public Value getValue() {
        return value;
    }

    /**
     * Returns 0 when the entry has no expiration.
     */
    public long getExpiresAtMillis() {
        return expiresAtMillis;
    }

    public boolean hasExpiration() {
        return expiresAtMillis > 0;
    }

    public boolean isExpired() {
        return hasExpiration()
                && System.currentTimeMillis() >= expiresAtMillis;
    }

    /**
     * Replaces the stored value while preserving its expiration.
     */
    public Entry withValue(Value newValue) {
        return new Entry(newValue, expiresAtMillis);
    }

    /**
     * Replaces the expiration timestamp while preserving the value.
     */
    public Entry withExpiration(long newExpiresAtMillis) {
        return new Entry(value, newExpiresAtMillis);
    }
}