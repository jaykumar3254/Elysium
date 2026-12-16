
package com.elysium.storage;

import com.elysium.model.HashValue;
import com.elysium.model.ListValue;
import com.elysium.model.SetValue;
import com.elysium.model.StringValue;
import com.elysium.model.Value;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReference;

import com.elysium.monitor.KeyInfo;
import java.util.ArrayList;
import java.util.Comparator;

import com.elysium.config.MemoryConfig;

public class MemoryStore implements DataStore {

    private final MemoryConfig memoryConfig;

    private final LRUEvictionPolicy evictionPolicy =
        new LRUEvictionPolicy();

    private final ConcurrentMap<String, Entry> storage =
        new ConcurrentHashMap<>();

    public MemoryStore() {
        this(MemoryConfig.fromSystemProperties());
    }

    public MemoryStore(MemoryConfig memoryConfig) {
        this.memoryConfig = Objects.requireNonNull(
                memoryConfig,
                "MemoryConfig cannot be null"
        );
    }

    public long getMaxMemoryBytes() {
        return memoryConfig.getMaxMemoryBytes();
    }
    public String getMemoryStatus(double usagePercent) {
        return memoryConfig.getMemoryStatus(usagePercent);
    }

    @Override
    public void set(String key, String value) {
        Objects.requireNonNull(key, "Key cannot be null");

        storage.compute(key, (k, currentEntry) -> {
            Entry updatedEntry = new Entry(new StringValue(value));
            evictionPolicy.recordAccess(k);
            return updatedEntry;
        });
    }

    @Override
    public String get(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        AtomicReference<String> result = new AtomicReference<>();

        storage.computeIfPresent(key, (k, entry) -> {
            if (entry.isExpired()) {
                evictionPolicy.remove(k);
                return null;
            }

            if (!(entry.getValue() instanceof StringValue stringValue)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value"
                );
            }

            result.set(stringValue.getValue());
            evictionPolicy.recordAccess(k);

            return entry;
        });

        return result.get();
    }

    @Override
    public void delete(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        storage.compute(key, (k, entry) -> {
            evictionPolicy.remove(k);
            return null;
        });
    }

    @Override
        public boolean exists(String key) {
            return getLiveEntry(key) != null;
        }

    @Override
    public long increment(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        AtomicReference<Long> result = new AtomicReference<>();

        storage.compute(key, (k, currentEntry) -> {
            if (currentEntry != null && currentEntry.isExpired()) {
                currentEntry = null;
            }
            Value currentValue = currentEntry == null
                    ? null : currentEntry.getValue();

            long current = getNumericValue(currentValue);
            long updated = Math.addExact(current, 1L);

            result.set(updated);

            long expiration = currentEntry == null
                    ? 0L : currentEntry.getExpiresAtMillis();

            return new Entry(
                    new StringValue(String.valueOf(updated)),
                    expiration
            );
        });

        return result.get();
    }

    @Override
    public long decrement(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        AtomicReference<Long> result = new AtomicReference<>();

        storage.compute(key, (k, currentEntry) -> {
            if (currentEntry != null && currentEntry.isExpired()) {
                currentEntry = null;
            }
            Value currentValue = currentEntry == null
                    ? null : currentEntry.getValue();

            long current = getNumericValue(currentValue);
            long updated = Math.subtractExact(current, 1L);

            result.set(updated);

            long expiration = currentEntry == null
                    ? 0L : currentEntry.getExpiresAtMillis();

            return new Entry(
                    new StringValue(String.valueOf(updated)),
                    expiration
            );
        });

        return result.get();
    }

    private long getNumericValue(Value value) {
        if (value == null) {
            return 0L;
        }

        if (!(value instanceof StringValue stringValue)) {
            throw new IllegalStateException(
                    "WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return Long.parseLong(stringValue.getValue());
    }

    @Override
    public long lpush(String key, List<String> values) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(values, "Values cannot be null");

        AtomicReference<Long> result = new AtomicReference<>(0L);

        storage.compute(key, (k, currentEntry) -> {
            if (currentEntry != null && currentEntry.isExpired()) {
                currentEntry = null;
            }
            ListValue list;

            if (currentEntry == null) {
                list = new ListValue();
            } else if (currentEntry.getValue() instanceof ListValue existing) {
                list = existing;
            } else {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            for (String value : values) {
                list.addFirst(value);
            }

            result.set((long) list.size());

            return currentEntry == null
                    ? new Entry(list) : currentEntry;
        });

        return result.get();
    }

    @Override
    public long rpush(String key, List<String> values) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(values, "Values cannot be null");

        AtomicReference<Long> result = new AtomicReference<>(0L);

        storage.compute(key, (k, currentEntry) -> {
            if (currentEntry != null && currentEntry.isExpired()) {
                currentEntry = null;
            }
            ListValue list;

            if (currentEntry == null) {
                list = new ListValue();
            } else if (currentEntry.getValue() instanceof ListValue existing) {
                list = existing;
            } else {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            for (String value : values) {
                list.addLast(value);
            }

            result.set((long) list.size());

            return currentEntry == null
                    ? new Entry(list) : currentEntry;
        });

        return result.get();
    }

    @Override
    public String lpop(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        AtomicReference<String> result = new AtomicReference<>();

        storage.computeIfPresent(key, (k, entry) -> {
            if (entry.isExpired()) {
                return null;
            }
            if (!(entry.getValue() instanceof ListValue list)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            if (list.size() == 0) {
                return null;
            }

            result.set(list.removeFirst());

            return list.size() == 0 ? null : entry;
        });

        return result.get();
    }

    @Override
    public String rpop(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        AtomicReference<String> result = new AtomicReference<>();

        storage.computeIfPresent(key, (k, entry) -> {
            if (entry.isExpired()) {
                return null;
            }
            if (!(entry.getValue() instanceof ListValue list)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            if (list.size() == 0) {
                return null;
            }

            result.set(list.removeLast());

            return list.size() == 0 ? null : entry;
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
        return list == null ? 0L : list.size();
    }

    private ListValue getExistingList(String key) {
        Entry entry = getLiveEntry(key);

        if (entry == null) {
            return null;
        }

        if (!(entry.getValue() instanceof ListValue list)) {
            throw new IllegalStateException(
                    "WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return list;
    }

    @Override
    public long sadd(String key, List<String> members) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(members, "Members cannot be null");

        AtomicReference<Long> added = new AtomicReference<>(0L);

        storage.compute(key, (k, currentEntry) -> {
            if (currentEntry != null && currentEntry.isExpired()) {
                currentEntry = null;
            }
            SetValue set;

            if (currentEntry == null) {
                set = new SetValue();
            } else if (currentEntry.getValue() instanceof SetValue existing) {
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

            return currentEntry == null
                    ? new Entry(set) : currentEntry;
        });

        return added.get();
    }

    @Override
    public long srem(String key, List<String> members) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(members, "Members cannot be null");

        AtomicReference<Long> removed = new AtomicReference<>(0L);

        storage.computeIfPresent(key, (k, entry) -> {
            if (entry.isExpired()) {
                return null;
            }
            if (!(entry.getValue() instanceof SetValue set)) {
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

            return set.size() == 0 ? null : entry;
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

    private SetValue getExistingSet(String key) {
        Entry entry = getLiveEntry(key);

        if (entry == null) {
            return null;
        }

        if (!(entry.getValue() instanceof SetValue set)) {
            throw new IllegalStateException(
                    "WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return set;
    }

    @Override
    public long hset(String key, String field, String value) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(field, "Field cannot be null");
        Objects.requireNonNull(value, "Value cannot be null");

        AtomicReference<Long> added = new AtomicReference<>(0L);

        storage.compute(key, (k, currentEntry) -> {
            if (currentEntry != null && currentEntry.isExpired()) {
                currentEntry = null;
            }
            HashValue hash;

            if (currentEntry == null) {
                hash = new HashValue();
            } else if (currentEntry.getValue() instanceof HashValue existing) {
                hash = existing;
            } else {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            added.set(hash.put(field, value) ? 1L : 0L);

            return currentEntry == null
                    ? new Entry(hash) : currentEntry;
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

        AtomicReference<Long> removed = new AtomicReference<>(0L);

        storage.computeIfPresent(key, (k, entry) -> {
            if (entry.isExpired()) {
                return null;
            }
            if (!(entry.getValue() instanceof HashValue hash)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value");
            }

            if (hash.remove(field)) {
                removed.set(1L);
            }

            return hash.size() == 0 ? null : entry;
        });

        return removed.get();
    }

    @Override
    public Map<String, String> hgetall(String key) {
        HashValue hash = getExistingHash(key);
        return hash == null ? Map.of() : hash.entries();
    }

    private HashValue getExistingHash(String key) {
        Entry entry = getLiveEntry(key);

        if (entry == null) {
            return null;
        }

        if (!(entry.getValue() instanceof HashValue hash)) {
            throw new IllegalStateException(
                    "WRONGTYPE Operation against a key holding the wrong kind of value");
        }

        return hash;
    }
    @Override
    public long expire(String key, long seconds) {
        Objects.requireNonNull(key, "Key cannot be null");

        long expirationTime = Math.addExact(
                System.currentTimeMillis(),
                Math.multiplyExact(seconds, 1000L)
        );

        AtomicReference<Long> result = new AtomicReference<>(0L);

        storage.computeIfPresent(key, (k, entry) -> {
            if (entry.isExpired()) {
                return null;
            }

            result.set(1L);
            return entry.withExpiration(expirationTime);
        });

        return result.get();
    }

    @Override
    public long ttl(String key) {
        Entry entry = getLiveEntry(key);

        if (entry == null) {
            return -2L;
        }

        if (!entry.hasExpiration()) {
            return -1L;
        }

        long remainingMillis =
                entry.getExpiresAtMillis() - System.currentTimeMillis();

        return Math.max(0L, remainingMillis / 1000L);
    }
    
    public int purgeExpiredEntries() {
        int removedCount = 0;

        for (Map.Entry<String, Entry> entry : storage.entrySet()) {
            if (removeIfUnchangedAndExpired(entry.getKey(), entry.getValue())) {
                removedCount++;
            }
        }

        return removedCount;
    }

    boolean removeIfUnchangedAndExpired(String key, Entry expectedEntry) {
        if (!expectedEntry.isExpired()) {
            return false;
        }

        return storage.computeIfPresent(key, (k, currentEntry) -> {
            if (currentEntry != expectedEntry || !currentEntry.isExpired()) {
                return currentEntry;
            }

            evictionPolicy.remove(k);
            return null;
        }) == null;
    }

    private Entry getLiveEntry(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        return storage.computeIfPresent(key, (k, entry) -> {
            if (entry.isExpired()) {
                evictionPolicy.remove(k);
                return null;
            }

            return entry;
        });
    }
    public long getTotalKeyCount() {
        long count = 0;

        for (String key : storage.keySet()) {
            if (getLiveEntry(key) != null) {
                count++;
            }
        }

        return count;
    }
    public long getEstimatedMemoryUsageBytes() {
        long total = 0;

        for (Map.Entry<String, Entry> item : storage.entrySet()) {
            Entry entry = getLiveEntry(item.getKey());

            if (entry != null) {
                long keyBytes = item.getKey()
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8).length;

                long valueBytes = entry.getValue().estimatedMemoryBytes();

                total = Math.addExact(total, keyBytes);
                total = Math.addExact(total, valueBytes);
            }
        }

        return total;
    }

public List<KeyInfo> getKeySnapshot() {
    List<KeyInfo> snapshot = new ArrayList<>();

    for (String key : storage.keySet()) {
        Entry entry = getLiveEntry(key);

        if (entry == null) {
            continue;
        }

        Value value = entry.getValue();

        String type;
        Object displayValue;

        if (value instanceof StringValue stringValue) {
            type = "STRING";
            displayValue = stringValue.getValue();

        } else if (value instanceof ListValue listValue) {
            type = "LIST";
            displayValue = listValue.range(0, -1);

        } else if (value instanceof SetValue setValue) {
            type = "SET";
            displayValue = setValue.members();

        } else if (value instanceof HashValue hashValue) {
            type = "HASH";
            displayValue = hashValue.entries();

        } else {
            type = "UNKNOWN";
            displayValue = null;
        }

        long ttl = ttl(key);

        snapshot.add(new KeyInfo(
                key,
                type,
                displayValue,
                ttl
        ));
    }

    snapshot.sort(Comparator.comparing(KeyInfo::key));

    return List.copyOf(snapshot);
}

public String getLeastRecentlyUsedKey() {
    return evictionPolicy.getLeastRecentlyUsedKey()
            .orElse(null);
}

public int getTrackedKeyCount() {
    return evictionPolicy.size();
}

}
