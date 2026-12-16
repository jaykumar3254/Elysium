package com.elysium.storage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Tracks key access order using the Least Recently Used (LRU) policy.
 *
 * The first entry is always the least recently used key.
 * The last entry is always the most recently used key.
 */
public final class LRUEvictionPolicy {

    private final Map<String, Boolean> accessOrder =
            new LinkedHashMap<>(16, 0.75f, true);

    /**
     * Records a successful access to a key.
     * Existing keys move to the most recently used position.
     */
    public synchronized void recordAccess(String key) {
        if (key == null) {
            throw new IllegalArgumentException("Key cannot be null");
        }

        accessOrder.put(key, Boolean.TRUE);
    }

    /**
     * Removes a key from access tracking.
     */
    public synchronized void remove(String key) {
        if (key != null) {
            accessOrder.remove(key);
        }
    }

    /**
     * Returns the least recently used key, if available.
     */
    public synchronized Optional<String> getLeastRecentlyUsedKey() {
        return accessOrder.isEmpty()
                ? Optional.empty()
                : Optional.of(accessOrder.keySet().iterator().next());
    }

    /**
     * Returns the number of tracked keys.
     */
    public synchronized int size() {
        return accessOrder.size();
    }

    /**
     * Checks whether a key is being tracked.
     */
    public synchronized boolean contains(String key) {
        return accessOrder.containsKey(key);
    }

    /**
     * Clears all tracked keys.
     */
    public synchronized void clear() {
        accessOrder.clear();
    }
}