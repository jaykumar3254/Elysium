package com.elysium.storage;

public interface DataStore {

    void set(String key, String value);

    String get(String key);

    void delete(String key);

    boolean exists(String key);

    long increment(String key);

    long decrement(String key);
}
