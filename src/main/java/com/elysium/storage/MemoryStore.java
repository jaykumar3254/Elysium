
package com.elysium.storage;

import com.elysium.model.HashValue;
import com.elysium.model.ListValue;
import com.elysium.model.StringValue;
import com.elysium.model.Value;

import com.elysium.model.SetValue;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReference;
import com.elysium.model.HashValue;
import java.util.Map;

public class MemoryStore implements DataStore {

    private final ConcurrentMap<String, Value> storage =
            new ConcurrentHashMap<>();

    @Override
    public void set(String key, String value) {
        storage.put(
                Objects.requireNonNull(key, "Key cannot be null"),
                new StringValue(value)
        );
    }

    @Override
    public String get(String key) {
        Value value = storage.get(key);

        if (value == null) {
            return null;
        }

        if (!(value instanceof StringValue stringValue)) {
            throw new IllegalStateException("WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return stringValue.getValue();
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

        return Long.parseLong(storage.compute(key, (k, currentValue) -> {
            long current = getNumericValue(currentValue);
            return new StringValue(String.valueOf(Math.addExact(current, 1L)));
        }) instanceof StringValue value ? value.getValue() : "0");
    }

    @Override
    public long decrement(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        return Long.parseLong(storage.compute(key, (k, currentValue) -> {
            long current = getNumericValue(currentValue);
            return new StringValue(String.valueOf(Math.subtractExact(current, 1L)));
        }) instanceof StringValue value ? value.getValue() : "0");
    }

    private long getNumericValue(Value value) {
        if (value == null) {
            return 0L;
        }

        if (!(value instanceof StringValue stringValue)) {
            throw new IllegalStateException("WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return Long.parseLong(stringValue.getValue());
    }

    private ListValue getOrCreateList(String key) {
        Value value = storage.compute(key, (k, current) -> {
            if (current == null) {
                return new ListValue();
            }

            if (!(current instanceof ListValue)) {
                throw new IllegalStateException("WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            return current;
        });

        return (ListValue) value;
    }

    private ListValue getExistingList(String key) {
        Value value = storage.get(key);

        if (value == null) {
            return null;
        }

        if (!(value instanceof ListValue listValue)) {
            throw new IllegalStateException("WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return listValue;
    }

    @Override
    public long lpush(String key, List<String> values) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(values, "Values cannot be null");

        return storage.compute(key, (k, current) -> {
            ListValue list;

            if (current == null) {
                list = new ListValue();
            } else if (current instanceof ListValue existing) {
                list = existing;
            } else {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            for (String value : values) {
                list.addFirst(value);
            }

            return list;
        }) instanceof ListValue list ? list.size() : 0;
    }

    @Override
    public long rpush(String key, List<String> values) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(values, "Values cannot be null");

        return storage.compute(key, (k, current) -> {
            ListValue list;

            if (current == null) {
                list = new ListValue();
            } else if (current instanceof ListValue existing) {
                list = existing;
            } else {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            for (String value : values) {
                list.addLast(value);
            }

            return list;
        }) instanceof ListValue list ? list.size() : 0;
    }

    @Override
    public String lpop(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        AtomicReference<String> result = new AtomicReference<>();

        storage.computeIfPresent(key, (k, current) -> {
            if (!(current instanceof ListValue list)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            result.set(list.removeFirst());

            return list.size() == 0 ? null : list;
        });

        return result.get();
    }

    @Override
    public String rpop(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        AtomicReference<String> result = new AtomicReference<>();

        storage.computeIfPresent(key, (k, current) -> {
            if (!(current instanceof ListValue list)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            result.set(list.removeLast());

            return list.size() == 0 ? null : list;
        });

        return result.get();
    }

    @Override
    public List<String> lrange(String key, int start, int stop) {
        ListValue list = getExistingList(key);

        return list == null ? List.of() : list.range(start, stop);
    }

    @Override
    public long llen(String key) {
        ListValue list = getExistingList(key);

        return list == null ? 0 : list.size();
    }

    private SetValue getOrCreateSet(String key) {
    Value value = storage.compute(key, (k, current) -> {
        if (current == null) {
            return new SetValue();
        }

        if (!(current instanceof SetValue)) {
            throw new IllegalStateException(
                    "WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return current;
    });

    return (SetValue) value;
    }

    private SetValue getExistingSet(String key) {
        Value value = storage.get(key);

        if (value == null) {
            return null;
        }

        if (!(value instanceof SetValue setValue)) {
            throw new IllegalStateException(
                    "WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return setValue;
    }

    @Override
    public long sadd(String key, List<String> members) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(members, "Members cannot be null");

        AtomicReference<Long> added = new AtomicReference<>(0L);

        storage.compute(key, (k, current) -> {
            SetValue set;

            if (current == null) {
                set = new SetValue();
            } else if (current instanceof SetValue existing) {
                set = existing;
            } else {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            long count = 0;

            for (String member : members) {
                if (set.add(member)) {
                    count++;
                }
            }

            added.set(count);
            return set;
        });

        return added.get();
    }

    @Override
    public long srem(String key, List<String> members) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(members, "Members cannot be null");

        AtomicReference<Long> removed = new AtomicReference<>(0L);

        storage.computeIfPresent(key, (k, current) -> {
            if (!(current instanceof SetValue set)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            long count = 0;

            for (String member : members) {
                if (set.remove(member)) {
                    count++;
                }
            }

            removed.set(count);
            return set.size() == 0 ? null : set;
        });

        return removed.get();
    }
    @Override
    public boolean sismember(String key, String member) {
        SetValue set = getExistingSet(key);
        return set != null && set.contains(member);
    }

    @Override
    public List<String> smembers(String key) {
        SetValue set = getExistingSet(key);
        return set == null ? List.of() : List.copyOf(set.members());
    }
    private HashValue getOrCreateHash(String key) {
        Value value = storage.compute(key, (k, current) -> {
            if (current == null) {
                return new HashValue();
            }

            if (!(current instanceof HashValue)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            return current;
        });

        return (HashValue) value;
    }

    private HashValue getExistingHash(String key) {
        Value value = storage.get(key);

        if (value == null) {
            return null;
        }

        if (!(value instanceof HashValue hashValue)) {
            throw new IllegalStateException(
                    "WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return hashValue;
    }
    @Override
    public long hset(String key, String field, String value) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(field, "Field cannot be null");
        Objects.requireNonNull(value, "Value cannot be null");

        AtomicReference<Long> added = new AtomicReference<>(0L);

        storage.compute(key, (k, current) -> {
            HashValue hash;

            if (current == null) {
                hash = new HashValue();
            } else if (current instanceof HashValue existing) {
                hash = existing;
            } else {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            added.set(hash.put(field, value) ? 1L : 0L);
            return hash;
        });

        return added.get();
    }

    @Override
    public String hget(String key, String field) {
        HashValue hash = getExistingHash(key);

        return hash == null ? null : hash.get(field);
    }

    @Override
    public long hdel(String key, String field) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(field, "Field cannot be null");

        final long[] removed = {0};

        storage.computeIfPresent(key, (k, current) -> {
            if (!(current instanceof HashValue hash)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            if (hash.remove(field)) {
                removed[0] = 1;
            }

            return hash.size() == 0 ? null : hash;
        });

        return removed[0];
    }

    @Override
    public Map<String, String> hgetall(String key) {
        HashValue hash = getExistingHash(key);

        return hash == null ? Map.of() : hash.entries();
    }
}
