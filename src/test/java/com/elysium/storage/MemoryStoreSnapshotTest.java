
package com.elysium.storage;

import com.elysium.config.MemoryConfig;
import com.elysium.model.StringValue;
import com.elysium.persistence.SnapshotData;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MemoryStoreSnapshotTest {

    @Test
    void shouldRestoreAllSupportedDataTypes() {

        MemoryStore source = new MemoryStore();

        source.set("string", "Elysium");
        source.rpush("list", List.of("Java", "Redis"));
        source.sadd("set", List.of("backend", "database"));
        source.hset("hash", "language", "Java");
        source.hset("hash", "version", "17");

        SnapshotData snapshot = source.createSnapshot();

        MemoryStore restored = new MemoryStore();
        restored.restoreSnapshot(snapshot);

        assertEquals("Elysium", restored.get("string"));
        assertEquals(
                List.of("Java", "Redis"),
                restored.lrange("list", 0, -1));

        assertTrue(restored.sismember("set", "backend"));
        assertTrue(restored.sismember("set", "database"));

        assertEquals(
                Map.of("language", "Java", "version", "17"),
                restored.hgetall("hash"));
    }

    @Test
    void shouldPreserveLruAccessOrder() {

        MemoryStore source = new MemoryStore();

        source.set("A", "one");
        source.set("B", "two");
        source.set("C", "three");

        // Move A to the most recently used position.
        assertEquals("one", source.get("A"));

        SnapshotData snapshot = source.createSnapshot();

        MemoryStore restored = new MemoryStore();
        restored.restoreSnapshot(snapshot);

        assertEquals("B", restored.getLeastRecentlyUsedKey());
    }

    @Test
    void shouldDiscardExpiredEntriesDuringRestore() {

        MemoryStore source = new MemoryStore();

        source.set("expired", "old");
        source.set("active", "current");

        source.expire("expired", 0);

        SnapshotData snapshot = source.createSnapshot();

        MemoryStore restored = new MemoryStore();
        restored.restoreSnapshot(snapshot);

        assertFalse(restored.exists("expired"));
        assertEquals("current", restored.get("active"));
    }

    @Test
    void shouldDiscardExpiredEntriesContainedInSnapshot() {

        long expiredTimestamp = System.currentTimeMillis() - 1_000;

        SnapshotData snapshot = new SnapshotData(
                Map.of(
                        "expired",
                        new Entry(
                                new StringValue("old"),
                                expiredTimestamp
                        ),
                        "active",
                        new Entry(new StringValue("current"))
                ),
                List.of("expired", "active")
        );

        MemoryStore restored = new MemoryStore();
        restored.restoreSnapshot(snapshot);

        assertFalse(restored.exists("expired"));
        assertEquals("current", restored.get("active"));
    }

    @Test
    void shouldRestoreEmptySnapshot() {

        MemoryStore restored = new MemoryStore();

        restored.set("old", "value");

        restored.restoreSnapshot(
                new SnapshotData(Map.of(), List.of()));

        assertFalse(restored.exists("old"));
        assertEquals(0, restored.getTrackedKeyCount());
    }

    @Test
    void shouldNotIncrementEvictionCountDuringRestore() {

        MemoryStore source = new MemoryStore();

        source.set("A", "one");
        source.set("B", "two");

        SnapshotData snapshot = source.createSnapshot();

        MemoryStore restored = new MemoryStore();

        restored.restoreSnapshot(snapshot);

        assertEquals(0, restored.getEvictedKeyCount());
        assertEquals(2, restored.getTrackedKeyCount());
    }

    @Test
    void shouldRejectSnapshotExceedingMemoryLimitWithoutChangingStore() {

        MemoryStore source =
                new MemoryStore(new MemoryConfig(8));

        source.set("A", "one");
        source.set("B", "two");

        SnapshotData snapshot = source.createSnapshot();

        MemoryStore target =
                new MemoryStore(new MemoryConfig(7));

        target.set("X", "Y");

        long evictionCountBefore = target.getEvictedKeyCount();

        assertThrows(
                IllegalStateException.class,
                () -> target.restoreSnapshot(snapshot));

        // Existing target data must remain untouched.
        assertEquals("Y", target.get("X"));
        assertFalse(target.exists("A"));
        assertFalse(target.exists("B"));

        assertEquals(
                evictionCountBefore,
                target.getEvictedKeyCount());
    }
}
