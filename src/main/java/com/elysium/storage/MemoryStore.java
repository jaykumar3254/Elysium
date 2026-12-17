package com.elysium.storage;

import com.elysium.config.MemoryConfig;
import com.elysium.model.HashValue;
import com.elysium.model.ListValue;
import com.elysium.model.SetValue;
import com.elysium.model.StringValue;
import com.elysium.model.Value;
import com.elysium.monitor.KeyInfo;
import com.elysium.persistence.SnapshotData;
import com.elysium.persistence.WALManager;
import com.elysium.persistence.WalTransaction;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

import com.elysium.persistence.WalOperation;
import com.elysium.persistence.WalReadResult;
import com.elysium.persistence.WalRecord;

public class MemoryStore implements DataStore {

    private final MemoryConfig memoryConfig;
    private volatile WALManager walManager;

    private final LRUEvictionPolicy evictionPolicy =
            new LRUEvictionPolicy();

    private final ConcurrentMap<String, Entry> storage =
            new ConcurrentHashMap<>();

    private final Object memoryLock = new Object();

    private final AtomicLong evictedKeyCount =
            new AtomicLong();

    public MemoryStore() {
        this(MemoryConfig.fromSystemProperties(), null);
    }

    public MemoryStore(MemoryConfig memoryConfig) {
        this(memoryConfig, null);
    }

    public MemoryStore(MemoryConfig memoryConfig, WALManager walManager) {
        this.memoryConfig = Objects.requireNonNull(
                memoryConfig,
                "MemoryConfig cannot be null"
        );
        this.walManager = walManager;
    }

    public void setWalManager(WALManager walManager) {
        synchronized (memoryLock) {
            this.walManager = walManager;
        }
    }

    public WALManager getWalManager() {
        return walManager;
    }

    public long getMaxMemoryBytes() {
        return memoryConfig.getMaxMemoryBytes();
    }

    public String getMemoryStatus(double usagePercent) {
        return memoryConfig.getMemoryStatus(usagePercent);
    }

    private void appendWal(List<WalTransaction.Operation> operations) {
        WALManager manager = this.walManager;
        if (manager == null || operations.isEmpty()) {
            return;
        }
        try {
            manager.append(new WalTransaction(operations));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to append WAL transaction", e);
        }
    }

    @Override
    public void set(String key, String value) {
        Objects.requireNonNull(key, "Key cannot be null");
        Objects.requireNonNull(value, "Value cannot be null");

        synchronized (memoryLock) {
            Entry replacement = new Entry(new StringValue(value));

            List<String> evicted = ensureCapacity(key, replacement);

            List<WalTransaction.Operation> ops = new ArrayList<>();
            for (String evictedKey : evicted) {
                ops.add(WalTransaction.delete(evictedKey));
            }
            ops.add(WalTransaction.put(key, replacement));
            appendWal(ops);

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
                appendWal(List.of(WalTransaction.delete(key)));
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
            if (storage.containsKey(key)) {
                appendWal(List.of(WalTransaction.delete(key)));
            }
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
            List<WalTransaction.Operation> ops = new ArrayList<>();

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                ops.add(WalTransaction.delete(key));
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

            List<String> evicted = ensureCapacity(key, replacement);
            for (String evictedKey : evicted) {
                ops.add(WalTransaction.delete(evictedKey));
            }
            ops.add(WalTransaction.put(key, replacement));
            appendWal(ops);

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
            List<WalTransaction.Operation> ops = new ArrayList<>();

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                ops.add(WalTransaction.delete(key));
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

            List<String> evicted = ensureCapacity(key, replacement);
            for (String evictedKey : evicted) {
                ops.add(WalTransaction.delete(evictedKey));
            }
            ops.add(WalTransaction.put(key, replacement));
            appendWal(ops);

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
            List<WalTransaction.Operation> ops = new ArrayList<>();

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                ops.add(WalTransaction.delete(key));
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

            List<String> evicted = ensureCapacity(key, replacement);
            for (String evictedKey : evicted) {
                ops.add(WalTransaction.delete(evictedKey));
            }
            ops.add(WalTransaction.put(key, replacement));
            appendWal(ops);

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
            List<WalTransaction.Operation> ops = new ArrayList<>();

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                ops.add(WalTransaction.delete(key));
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

            List<String> evicted = ensureCapacity(key, replacement);
            for (String evictedKey : evicted) {
                ops.add(WalTransaction.delete(evictedKey));
            }
            ops.add(WalTransaction.put(key, replacement));
            appendWal(ops);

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
                appendWal(List.of(WalTransaction.delete(key)));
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
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return null;
            }

            ListValue copyList = new ListValue();
            for (String item : list.range(0, -1)) {
                copyList.addLast(item);
            }
            String result = copyList.removeFirst();

            if (copyList.size() == 0) {
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
            } else {
                Entry replacement = new Entry(copyList, entry.getExpiresAtMillis());
                appendWal(List.of(WalTransaction.put(key, replacement)));
                storage.put(key, replacement);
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
                appendWal(List.of(WalTransaction.delete(key)));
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
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return null;
            }

            ListValue copyList = new ListValue();
            for (String item : list.range(0, -1)) {
                copyList.addLast(item);
            }
            String result = copyList.removeLast();

            if (copyList.size() == 0) {
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
            } else {
                Entry replacement = new Entry(copyList, entry.getExpiresAtMillis());
                appendWal(List.of(WalTransaction.put(key, replacement)));
                storage.put(key, replacement);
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
            List<WalTransaction.Operation> ops = new ArrayList<>();

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                ops.add(WalTransaction.delete(key));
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

            List<String> evicted = ensureCapacity(key, replacement);
            for (String evictedKey : evicted) {
                ops.add(WalTransaction.delete(evictedKey));
            }
            ops.add(WalTransaction.put(key, replacement));
            appendWal(ops);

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
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return 0L;
            }

            if (!(entry.getValue() instanceof SetValue set)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value"
                );
            }

            SetValue copySet = new SetValue();
            for (String existing : set.members()) {
                copySet.add(existing);
            }

            long removed = 0L;

            for (String member : members) {
                if (copySet.remove(member)) {
                    removed++;
                }
            }

            if (copySet.size() == 0) {
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
            } else if (removed > 0) {
                Entry replacement = new Entry(copySet, entry.getExpiresAtMillis());
                appendWal(List.of(WalTransaction.put(key, replacement)));
                storage.put(key, replacement);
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
            List<WalTransaction.Operation> ops = new ArrayList<>();

            if (currentEntry != null && currentEntry.isExpired()) {
                storage.remove(key, currentEntry);
                evictionPolicy.remove(key);
                ops.add(WalTransaction.delete(key));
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

            List<String> evicted = ensureCapacity(key, replacement);
            for (String evictedKey : evicted) {
                ops.add(WalTransaction.delete(evictedKey));
            }
            ops.add(WalTransaction.put(key, replacement));
            appendWal(ops);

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
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return 0L;
            }

            if (!(entry.getValue() instanceof HashValue hash)) {
                throw new IllegalStateException(
                        "WRONGTYPE Operation against a key holding the wrong kind of value"
                );
            }

            HashValue copyHash = new HashValue();
            hash.entries().forEach(copyHash::put);
            boolean removed = copyHash.remove(field);

            if (copyHash.size() == 0) {
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
            } else if (removed) {
                Entry replacement = new Entry(copyHash, entry.getExpiresAtMillis());
                appendWal(List.of(WalTransaction.put(key, replacement)));
                storage.put(key, replacement);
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
                appendWal(List.of(WalTransaction.delete(key)));
                storage.remove(key, entry);
                evictionPolicy.remove(key);
                return 0L;
            }

            Entry updated = entry.withExpiration(expirationTime);
            appendWal(List.of(WalTransaction.put(key, updated)));
            storage.put(key, updated);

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
     * Returns the list of keys evicted during capacity reclamation.
     */
    private List<String> ensureCapacity(String protectedKey, Entry replacement) {

        if (!Thread.holdsLock(memoryLock)) {
            throw new IllegalStateException(
                    "Capacity management requires memoryLock"
            );
        }

        Objects.requireNonNull(protectedKey, "Key cannot be null");
        Objects.requireNonNull(replacement, "Replacement cannot be null");

        List<String> evictedKeys = new ArrayList<>();
        long maxMemory = memoryConfig.getMaxMemoryBytes();

        purgeExpiredEntriesLocked();

        long replacementBytes =
                getEntryMemoryBytes(protectedKey, replacement);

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

        long projectedUsage = Math.addExact(
                Math.subtractExact(currentUsage, oldBytes),
                replacementBytes
        );

        if (projectedUsage <= maxMemory) {
            return evictedKeys;
        }

        List<String> candidates =
                evictionPolicy.getKeysInAccessOrderExcluding(protectedKey);

        long reclaimableBytes = 0L;

        for (String candidate : candidates) {

            Entry candidateEntry = storage.get(candidate);

            if (candidateEntry == null) {
                evictionPolicy.remove(candidate);
                continue;
            }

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

        if (Math.subtractExact(
                projectedUsage,
                reclaimableBytes
        ) > maxMemory) {
            throw new IllegalStateException(
                    "Unable to free enough memory"
            );
        }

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
                evictedKeys.add(candidate);

                projectedUsage = Math.subtractExact(
                        projectedUsage,
                        candidateBytes
                );
            }
        }

        if (projectedUsage > maxMemory) {
            throw new IllegalStateException(
                    "Memory limit could not be satisfied"
            );
        }

        return evictedKeys;
    }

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

            storage.clear();
            evictionPolicy.clear();

            storage.putAll(restoredEntries);

            for (String key : restoredOrder) {
                evictionPolicy.recordAccess(key);
            }
        }
    }

    /**
     * Replays validated WAL records onto the in-memory store without
     * re-appending them to the WAL.
     *
     * Expired PUT entries are skipped and removed if already present.
     */
    public int replayWal(WalReadResult walResult) {
        Objects.requireNonNull(walResult, "WAL read result cannot be null");

        int replayedRecords = 0;

        synchronized (memoryLock) {
            WALManager previousWal = this.walManager;
            this.walManager = null;

            try {
                for (WalRecord record : walResult.getRecords()) {
                    for (WalTransaction.Operation op : record.getTransaction().getOperations()) {
                        String key = op.getKey();

                        switch (op.getType()) {
                            case PUT -> {
                                Entry entry = op.getEntry();
                                if (entry == null || entry.isExpired()) {
                                    storage.remove(key);
                                    evictionPolicy.remove(key);
                                } else {
                                    Entry copy = copyEntry(entry);
                                    storage.put(key, copy);
                                    evictionPolicy.recordAccess(key);
                                }
                            }
                            case DELETE -> {
                                storage.remove(key);
                                evictionPolicy.remove(key);
                            }
                            case ACCESS -> {
                                if (storage.containsKey(key)) {
                                    evictionPolicy.recordAccess(key);
                                }
                            }
                        }
                    }
                    replayedRecords++;
                }
            } finally {
                this.walManager = previousWal;
            }
        }

        return replayedRecords;
    }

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