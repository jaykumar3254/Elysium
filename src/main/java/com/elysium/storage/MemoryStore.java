package com.elysium.storage;

import java.util.HashMap;
import java.util.Map;

public class MemoryStore implements DataStore {

    private final Map<String, String> storage = new HashMap<>();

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
}
