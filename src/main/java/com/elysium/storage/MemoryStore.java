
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

import com.elysium.monitor.KeyInfo;

import com.elysium.config.MemoryConfig;

import com.elysium.persistence.SnapshotData;

public class MemoryStore implements DataStore {

    private final MemoryConfig memoryConfig;

    private final LRUEvictionPolicy evictionPolicy =
        new LRUEvictionPolicy();

    private final ConcurrentMap<String, Entry> storage =
        new ConcurrentHashMap<>();

    private final Object memoryLock = new Object();

    private final java.util.concurrent.atomic.AtomicLong evictedKeyCount =
            new java.util.concurrent.atomic.AtomicLong();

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
        Objects.requireNonNull(value, "Value cannot be null");

        synchronized (memoryLock) {
            Entry replacement = new Entry(new StringValue(value));

            ensureCapacity(key, replacement);

            storage.put(key, replacement);
            evictionPolicy.recordAccess(key);
        }
    }


    @Override
    public String get(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        synchronized (memoryLock) {
            Entry entry = storage.get(key);

            if (entry == null) {
                return null;
            }

            if (entry.isExpired()) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return null;
            }

            if (!(entry.getValue() instanceof StringValue stringValue)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value"
                );
            }

            evictionPolicy.recordAccess(key);

            return stringValue.getValue();
        }
    }

    @Override
    public void delete(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        synchronized (memoryLock) {
            storage.remove(key);
            evictionPolicy.remove(key);
        }
    }

    @Override
        public boolean exists(String key) {
            return getLiveEntry(key) != null;
        }

    
    @Override
    public long increment(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        synchronized (memoryLock) {
            Entry currentEntry = storage.get(key);

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                currentEntry = null;
            }

            Value currentValue = currentEntry == null
                    ? null : currentEntry.getValue();

            long current = getNumericValue(currentValue);
            long updated = Math.addExact(current, 1L);

            long expiration = currentEntry == null
                    ? 0L : currentEntry.getExpiresAtMillis();

            Entry replacement = new Entry(
                    new StringValue(String.valueOf(updated)),
                    expiration
            );

            ensureCapacity(key, replacement);

            storage.put(key, replacement);
            evictionPolicy.recordAccess(key);

            return updated;
        }
    }

    @Override
    public long decrement(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        synchronized (memoryLock) {
            Entry currentEntry = storage.get(key);

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                currentEntry = null;
            }

            Value currentValue = currentEntry == null
                    ? null : currentEntry.getValue();

            long current = getNumericValue(currentValue);
            long updated = Math.subtractExact(current, 1L);

            long expiration = currentEntry == null
                    ? 0L : currentEntry.getExpiresAtMillis();

            Entry replacement = new Entry(
                    new StringValue(String.valueOf(updated)),
                    expiration
            );

            ensureCapacity(key, replacement);

            storage.put(key, replacement);
            evictionPolicy.recordAccess(key);

            return updated;
        }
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

        synchronized (memoryLock) {
            Entry currentEntry = storage.get(key);

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                currentEntry = null;
            }

            ListValue replacementList = new ListValue();
            long expiration = 0L;

            if (currentEntry != null) {
                if (!(currentEntry.getValue() instanceof ListValue existing)) {
                    throw new IllegalStateException(
                            "WRONGTYPE Operation against a key holding the wrong kind of value"
                    );
                }

                for (String item : existing.range(0, -1)) {
                    replacementList.addLast(item);
                }

                expiration = currentEntry.getExpiresAtMillis();
            }

            for (String value : values) {
                Objects.requireNonNull(value, "List value cannot be null");
                replacementList.addFirst(value);
            }

            Entry replacement = new Entry(replacementList, expiration);

            ensureCapacity(key, replacement);

            storage.put(key, replacement);
            evictionPolicy.recordAccess(key);

            return replacementList.size();
        }
    }

    @Override
    public long rpush(String key, List<String> values) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(values, "Values cannot be null");

        synchronized (memoryLock) {
            Entry currentEntry = storage.get(key);

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                currentEntry = null;
            }

            ListValue replacementList = new ListValue();
            long expiration = 0L;

            if (currentEntry != null) {
                if (!(currentEntry.getValue() instanceof ListValue existing)) {
                    throw new IllegalStateException(
                            "WRONGTYPE Operation against a key holding the wrong kind of value"
                    );
                }

                for (String item : existing.range(0, -1)) {
                    replacementList.addLast(item);
                }

                expiration = currentEntry.getExpiresAtMillis();
            }

            for (String value : values) {
                Objects.requireNonNull(value, "List value cannot be null");
                replacementList.addLast(value);
            }

            Entry replacement = new Entry(replacementList, expiration);

            ensureCapacity(key, replacement);

            storage.put(key, replacement);
            evictionPolicy.recordAccess(key);

            return replacementList.size();
        }
    }


    
    @Override
    public String lpop(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        synchronized (memoryLock) {
            Entry entry = storage.get(key);

            if (entry == null) {
                return null;
            }

            if (entry.isExpired()) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return null;
            }

            if (!(entry.getValue() instanceof ListValue list)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value"
                );
            }

            if (list.size() == 0) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return null;
            }

            String result = list.removeFirst();

            if (list.size() == 0) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
            } else {
                evictionPolicy.recordAccess(key);
            }

            return result;
        }
    }

    @Override
    public String rpop(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        synchronized (memoryLock) {
            Entry entry = storage.get(key);

            if (entry == null) {
                return null;
            }

            if (entry.isExpired()) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return null;
            }

            if (!(entry.getValue() instanceof ListValue list)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value"
                );
            }

            if (list.size() == 0) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return null;
            }

            String result = list.removeLast();

            if (list.size() == 0) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
            } else {
                evictionPolicy.recordAccess(key);
            }

            return result;
        }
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

        synchronized (memoryLock) {
            Entry currentEntry = storage.get(key);

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                currentEntry = null;
            }

            SetValue replacementSet = new SetValue();
            long expiration = 0L;

            if (currentEntry != null) {
                if (!(currentEntry.getValue() instanceof SetValue existing)) {
                    throw new IllegalStateException(
                            "WRONGTYPE Operation against a key holding the wrong kind of value"
                    );
                }

                for (String member : existing.members()) {
                    replacementSet.add(member);
                }

                expiration = currentEntry.getExpiresAtMillis();
            }

            long added = 0L;

            for (String member : members) {
                Objects.requireNonNull(member, "Set member cannot be null");

                if (replacementSet.add(member)) {
                    added++;
                }
            }

            Entry replacement = new Entry(replacementSet, expiration);

            ensureCapacity(key, replacement);

            storage.put(key, replacement);
            evictionPolicy.recordAccess(key);

            return added;
        }
    }


    @Override
    public long srem(String key, List<String> members) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(members, "Members cannot be null");

        synchronized (memoryLock) {
            Entry entry = storage.get(key);

            if (entry == null) {
                return 0L;
            }

            if (entry.isExpired()) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return 0L;
            }

            if (!(entry.getValue() instanceof SetValue set)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value"
                );
            }

            long removed = 0L;

            for (String member : members) {
                if (set.remove(member)) {
                    removed++;
                }
            }

            if (set.size() == 0) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
            } else if (removed > 0) {
                evictionPolicy.recordAccess(key);
            }

            return removed;
        }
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

        synchronized (memoryLock) {
            Entry currentEntry = storage.get(key);

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                currentEntry = null;
            }

            HashValue replacementHash = new HashValue();
            long expiration = 0L;

            if (currentEntry != null) {
                if (!(currentEntry.getValue() instanceof HashValue existing)) {
                    throw new IllegalStateException(
                            "WRONGTYPE Operation against a key holding the wrong kind of value"
                    );
                }

                existing.entries().forEach(replacementHash::put);
                expiration = currentEntry.getExpiresAtMillis();
            }

            boolean added = replacementHash.put(field, value);

            Entry replacement = new Entry(replacementHash, expiration);

            ensureCapacity(key, replacement);

            storage.put(key, replacement);
            evictionPolicy.recordAccess(key);

            return added ? 1L : 0L;
        }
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

        synchronized (memoryLock) {
            Entry entry = storage.get(key);

            if (entry == null) {
                return 0L;
            }

            if (entry.isExpired()) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return 0L;
            }

            if (!(entry.getValue() instanceof HashValue hash)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value"
                );
            }

            boolean removed = hash.remove(field);

            if (hash.size() == 0) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
            } else if (removed) {
                evictionPolicy.recordAccess(key);
            }

            return removed ? 1L : 0L;
        }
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

        synchronized (memoryLock) {
            Entry entry = storage.get(key);

            if (entry == null) {
                return 0L;
            }

            if (entry.isExpired()) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return 0L;
            }

            storage.put(key, entry.withExpiration(expirationTime));

            return 1L;
        }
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
        synchronized (memoryLock) {
            return purgeExpiredEntriesLocked();
        }
    }

    boolean removeIfUnchangedAndExpired(
            String key,
            Entry expectedEntry
    ) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(expectedEntry, "Expected entry cannot be null");

        synchronized (memoryLock) {
            if (!expectedEntry.isExpired()) {
                return false;
            }

            Entry currentEntry = storage.get(key);

            if (currentEntry != expectedEntry || !currentEntry.isExpired()) {
                return false;
            }

            if (storage.remove(key, expectedEntry)) {
                evictionPolicy.remove(key);
                return true;
            }

            return false;
        }
    }

    private Entry getLiveEntry(String key) {
        Objects.requireNonNull(key, "Key cannot be null");

        synchronized (memoryLock) {
            Entry entry = storage.get(key);

            if (entry == null) {
                return null;
            }

            if (entry.isExpired()) {
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return null;
            }

            return entry;
        }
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

public long getEvictedKeyCount() {
    return evictedKeyCount.get();
}

private long getEntryMemoryBytes(String key, Entry entry) {
    long keyBytes = key.getBytes(
            java.nio.charset.StandardCharsets.UTF_8
    ).length;

    return Math.addExact(
            keyBytes,
            entry.getValue().estimatedMemoryBytes()
    );
}

    /**
     * Calculates memory usage without modifying LRU access order.
     * Caller must hold memoryLock.
     */
    private long calculateCurrentMemoryUsage() {
        long total = 0L;

        for (Map.Entry<String, Entry> item : storage.entrySet()) {
            Entry entry = item.getValue();

            if (!entry.isExpired()) {
                total = Math.addExact(
                        total,
                        getEntryMemoryBytes(item.getKey(), entry)
                );
            }
        }

        return total;
    }

    /**
     * Removes expired entries and their LRU tracking.
     * Caller must hold memoryLock.
     */
    private int purgeExpiredEntriesLocked() {
        int removedCount = 0;

        for (Map.Entry<String, Entry> item : storage.entrySet()) {
            String key = item.getKey();
            Entry expected = item.getValue();

            if (!expected.isExpired()) {
                continue;
            }

            Entry current = storage.get(key);

            if (current == expected && current.isExpired()) {
                if (storage.remove(key, expected)) {
                    evictionPolicy.remove(key);
                    removedCount++;
                }
            }
        }

        return removedCount;
    }
    
/**
 * Ensures that a replacement entry fits within the configured limit.
 *
 * Must be called while holding memoryLock.
 */
private void ensureCapacity(String protectedKey, Entry replacement) {

    if (!Thread.holdsLock(memoryLock)) {
        throw new IllegalStateException(
                "Capacity management requires memoryLock"
        );
    }

    Objects.requireNonNull(protectedKey, "Key cannot be null");
    Objects.requireNonNull(replacement, "Replacement cannot be null");

    long maxMemory = memoryConfig.getMaxMemoryBytes();

    // Remove expired entries before calculating memory usage.
    purgeExpiredEntriesLocked();

    long replacementBytes =
            getEntryMemoryBytes(protectedKey, replacement);

    // A single entry must fit independently.
    if (replacementBytes > maxMemory) {
        throw new IllegalStateException(
                "Entry exceeds maximum memory limit"
        );
    }

    long currentUsage = calculateCurrentMemoryUsage();

    Entry existingEntry = storage.get(protectedKey);

    long oldBytes = existingEntry == null
            ? 0L
            : getEntryMemoryBytes(protectedKey, existingEntry);

    // Calculate projected memory after replacing the target key.
    long projectedUsage = Math.addExact(
            Math.subtractExact(currentUsage, oldBytes),
            replacementBytes
    );

    if (projectedUsage <= maxMemory) {
        return;
    }

    /*
     * Phase 1: Preflight.
     * Determine whether enough memory can be reclaimed
     * before actually removing any existing keys.
     */
    List<String> candidates =
            evictionPolicy.getKeysInAccessOrderExcluding(protectedKey);

    long reclaimableBytes = 0L;

    for (String candidate : candidates) {

        Entry candidateEntry = storage.get(candidate);

        // Clean up stale tracking information.
        if (candidateEntry == null) {
            evictionPolicy.remove(candidate);
            continue;
        }

        // Expired entries should already have been purged.
        if (candidateEntry.isExpired()) {
            if (storage.remove(candidate, candidateEntry)) {
                evictionPolicy.remove(candidate);
            }
            continue;
        }

        reclaimableBytes = Math.addExact(
                reclaimableBytes,
                getEntryMemoryBytes(candidate, candidateEntry)
        );

        if (Math.subtractExact(
                projectedUsage,
                reclaimableBytes
        ) <= maxMemory) {
            break;
        }
    }

    // Do not partially evict if sufficient capacity is unavailable.
    if (Math.subtractExact(
            projectedUsage,
            reclaimableBytes
    ) > maxMemory) {
        throw new IllegalStateException(
                "Unable to free enough memory"
        );
    }

    /*
     * Phase 2: Eviction.
     * Preflight confirmed sufficient capacity.
     * Remove candidates in LRU order.
     */
    for (String candidate : candidates) {

        if (projectedUsage <= maxMemory) {
            break;
        }

        Entry candidateEntry = storage.get(candidate);

        if (candidateEntry == null) {
            evictionPolicy.remove(candidate);
            continue;
        }

        if (candidateEntry.isExpired()) {
            if (storage.remove(candidate, candidateEntry)) {
                evictionPolicy.remove(candidate);

                projectedUsage = Math.subtractExact(
                        projectedUsage,
                        getEntryMemoryBytes(candidate, candidateEntry)
                );
            }
            continue;
        }

        long candidateBytes =
                getEntryMemoryBytes(candidate, candidateEntry);

        if (storage.remove(candidate, candidateEntry)) {
            evictionPolicy.remove(candidate);
            evictedKeyCount.incrementAndGet();

            projectedUsage = Math.subtractExact(
                    projectedUsage,
                    candidateBytes
            );
        }
    }

    // Defensive invariant check.
    if (projectedUsage > maxMemory) {
        throw new IllegalStateException(
                "Memory limit could not be satisfied"
        );
    }
}


/**
 * Creates a consistent, independent snapshot of the current store.
 * Expired entries are excluded.
 */
public SnapshotData createSnapshot() {

    synchronized (memoryLock) {
        purgeExpiredEntriesLocked();

        Map<String, Entry> snapshotEntries = new java.util.LinkedHashMap<>();

        for (Map.Entry<String, Entry> item : storage.entrySet()) {
            snapshotEntries.put(
                    item.getKey(),
                    copyEntry(item.getValue()));
        }

        List<String> accessOrder =
                evictionPolicy.getKeysInAccessOrder();

        accessOrder = accessOrder.stream()
                .filter(snapshotEntries::containsKey)
                .toList();

        return new SnapshotData(snapshotEntries, accessOrder);
    }
}

/**
 * Restores a fully validated snapshot.
 *
 * The existing store remains unchanged if validation fails.
 * Expired entries are discarded.
 */
public void restoreSnapshot(SnapshotData snapshot) {

    Objects.requireNonNull(snapshot, "Snapshot cannot be null");

    synchronized (memoryLock) {

        Map<String, Entry> restoredEntries =
                new java.util.LinkedHashMap<>();

        long restoredMemory = 0L;

        for (Map.Entry<String, Entry> item
                : snapshot.getEntries().entrySet()) {

            String key = Objects.requireNonNull(
                    item.getKey(), "Snapshot key cannot be null");

            Entry entry = Objects.requireNonNull(
                    item.getValue(), "Snapshot entry cannot be null");

            if (entry.isExpired()) {
                continue;
            }

            Entry copy = copyEntry(entry);

            restoredMemory = Math.addExact(
                    restoredMemory,
                    getEntryMemoryBytes(key, copy));

            if (restoredMemory > memoryConfig.getMaxMemoryBytes()) {
                throw new IllegalStateException(
                        "Snapshot exceeds configured maximum memory");
            }

            restoredEntries.put(key, copy);
        }

        // Validate LRU metadata before changing the live store.
        List<String> restoredOrder = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();

        for (String key : snapshot.getAccessOrder()) {
            if (restoredEntries.containsKey(key) && seen.add(key)) {
                restoredOrder.add(key);
            }
        }

        if (restoredOrder.size() != restoredEntries.size()) {
            throw new IllegalArgumentException(
                    "Snapshot access order is incomplete");
        }

        // All validation is complete. Publish the restored state.
        storage.clear();
        evictionPolicy.clear();

        storage.putAll(restoredEntries);

        for (String key : restoredOrder) {
            evictionPolicy.recordAccess(key);
        }

        // Restoration is not an eviction event.
    }
}

/**
 * Deep-copies an Entry and its underlying Value.
 */
private Entry copyEntry(Entry entry) {

    Value value = entry.getValue();
    Value copy;

    if (value instanceof StringValue stringValue) {
        copy = new StringValue(stringValue.getValue());

    } else if (value instanceof ListValue listValue) {
        ListValue listCopy = new ListValue();

        for (String item : listValue.range(0, -1)) {
            listCopy.addLast(item);
        }

        copy = listCopy;

    } else if (value instanceof SetValue setValue) {
        SetValue setCopy = new SetValue();

        for (String member : setValue.members()) {
            setCopy.add(member);
        }

        copy = setCopy;

    } else if (value instanceof HashValue hashValue) {
        HashValue hashCopy = new HashValue();

        hashValue.entries().forEach(hashCopy::put);

        copy = hashCopy;

    } else {
        throw new IllegalArgumentException(
                "Unsupported snapshot value type");
    }

    return new Entry(copy, entry.getExpiresAtMillis());
}


}