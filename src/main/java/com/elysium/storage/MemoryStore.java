
package com.elysium.storage;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class MemoryStore implements DataStore {

    private final ConcurrentMap<String, String> storage =
            new ConcurrentHashMap<>();

    @Override
    public void set(String key, String value) {
        storage.put(key, value);
    }

    @Override
    public String get(String key) {
        return storage.get(key);
    }

    @Override
    public void delete(String key) {
        storage.remove(key);
    }

    @Override
    public boolean exists(String key) {
        return storage.containsKey(key);
    }
    @Override
    public long increment(String key) {
    Objects.requireNonNull(key, "Key cannot be null");

        return Long.parseLong(
                storage.compute(key, (k, currentValue) -> {
                    long current = currentValue == null
                            ? 0L
                            : Long.parseLong(currentValue);

                    return String.valueOf(Math.addExact(current, 1L));
                })
        );
    }

    @Override
    public long decrement(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        return Long.parseLong(
                storage.compute(key, (k, currentValue) -> {
                    long current = currentValue == null
                            ? 0L
                            : Long.parseLong(currentValue);

                    return String.valueOf(Math.subtractExact(current, 1L));
                })
        );
    }
}
