
package com.elysium.storage;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.elysium.config.MemoryConfig;
import com.elysium.model.StringValue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import static org.junit.jupiter.api.Assertions.*;

class MemoryStoreTest {

    private MemoryStore store;

        @Test
    void shouldUseDefaultMaximumMemory() {
        MemoryStore defaultStore = new MemoryStore();

        assertEquals(
                512L * 1024 * 1024,
                defaultStore.getMaxMemoryBytes()
        );
    }

    @Test
    void shouldUseCustomMaximumMemory() {
        long customLimit = 100L * 1024 * 1024;

        MemoryStore customStore =
                new MemoryStore(new MemoryConfig(customLimit));

        assertEquals(customLimit, customStore.getMaxMemoryBytes());
    }

    @Test
    void shouldRejectZeroOrNegativeMaximumMemory() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MemoryConfig(0)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new MemoryConfig(-1)
        );
    }

    @BeforeEach
    void setUp() {
        store = new MemoryStore();
    }

    @Test
    void getShouldReturnStoredValue() {
        store.set("name", "Elysium");

        assertEquals("Elysium", store.get("name"));
    }

    @Test
    void getShouldReturnNullForMissingKey() {
        assertNull(store.get("missing"));
    }

    @Test
    void deleteShouldRemoveKey() {
        store.set("name", "Elysium");

        store.delete("name");

        assertFalse(store.exists("name"));
        assertNull(store.get("name"));
    }

    @Test
    void deleteShouldNotFailForMissingKey() {
        assertDoesNotThrow(() -> store.delete("missing"));
    }

    @Test
    void existsShouldReturnTrueForExistingKey() {
        store.set("name", "Elysium");

        assertTrue(store.exists("name"));
    }

    @Test
    void existsShouldReturnFalseForMissingKey() {
        assertFalse(store.exists("missing"));
    }
    @Test
void setShouldStoreValue() {
    store.set("name", "Elysium");

    assertEquals("Elysium", store.get("name"));
}

@Test
void setShouldOverwriteExistingValue() {
    store.set("name", "OldValue");

    store.set("name", "NewValue");

    assertEquals("NewValue", store.get("name"));
}

@Test
void setShouldStoreMultipleKeysIndependently() {
    store.set("name", "Elysium");
    store.set("version", "1.0");

    assertEquals("Elysium", store.get("name"));
    assertEquals("1.0", store.get("version"));
}

@Test
void incrementShouldInitializeMissingKeyToOne() {
    long result = store.increment("counter");

    assertEquals(1L, result);
    assertEquals("1", store.get("counter"));
}

@Test
void incrementShouldIncreaseExistingValue() {
    store.set("counter", "10");

    long result = store.increment("counter");

    assertEquals(11L, result);
    assertEquals("11", store.get("counter"));
}

@Test
void incrementShouldSupportSequentialIncrements() {
    assertEquals(1L, store.increment("counter"));
    assertEquals(2L, store.increment("counter"));
    assertEquals(3L, store.increment("counter"));

    assertEquals("3", store.get("counter"));
}

@Test
void incrementShouldRejectNonNumericValue() {
    store.set("counter", "hello");

    assertThrows(
            NumberFormatException.class,
            () -> store.increment("counter")
    );

    assertEquals("hello", store.get("counter"));
}

@Test
void incrementShouldThrowExceptionOnLongOverflow() {
    store.set("counter", String.valueOf(Long.MAX_VALUE));

    assertThrows(
            ArithmeticException.class,
            () -> store.increment("counter")
    );

    assertEquals(String.valueOf(Long.MAX_VALUE), store.get("counter"));
}

@Test
void decrementShouldInitializeMissingKeyToNegativeOne() {
    long result = store.decrement("counter");

    assertEquals(-1L, result);
    assertEquals("-1", store.get("counter"));
}

@Test
void decrementShouldDecreaseExistingValue() {
    store.set("counter", "10");

    long result = store.decrement("counter");

    assertEquals(9L, result);
    assertEquals("9", store.get("counter"));
}

@Test
void decrementShouldSupportSequentialDecrements() {
    assertEquals(-1L, store.decrement("counter"));
    assertEquals(-2L, store.decrement("counter"));
    assertEquals(-3L, store.decrement("counter"));

    assertEquals("-3", store.get("counter"));
}

@Test
void decrementShouldSupportNegativeValues() {
    store.set("counter", "-5");

    long result = store.decrement("counter");

    assertEquals(-6L, result);
    assertEquals("-6", store.get("counter"));
}

@Test
void decrementShouldRejectNonNumericValue() {
    store.set("counter", "hello");

    assertThrows(
            NumberFormatException.class,
            () -> store.decrement("counter")
    );

    assertEquals("hello", store.get("counter"));
}

@Test
void decrementShouldThrowExceptionOnLongUnderflow() {
    store.set("counter", String.valueOf(Long.MIN_VALUE));

    assertThrows(
            ArithmeticException.class,
            () -> store.decrement("counter")
    );

    assertEquals(String.valueOf(Long.MIN_VALUE), store.get("counter"));
}

@Test
void shouldHandleOneHundredConcurrentIncrements() throws Exception {
    int numberOfIncrements = 100;

    ExecutorService executor = Executors.newFixedThreadPool(10);
    List<Future<Long>> futures = new ArrayList<>();

    try {
        for (int i = 0; i < numberOfIncrements; i++) {
            futures.add(executor.submit(() -> store.increment("counter")));
        }

        List<Long> results = new ArrayList<>();

for (Future<Long> future : futures) {
    results.add(future.get());
}

assertEquals(100, results.size());
assertEquals(100, results.stream().distinct().count());

assertEquals(
        100L,
        results.stream().mapToLong(Long::longValue).max().orElse(0L)
);

assertEquals("100", store.get("counter"));

    } finally {
        executor.shutdownNow();
    }
}
@Test
void shouldHandleOneHundredConcurrentDecrements() throws Exception {
    int numberOfDecrements = 100;

    ExecutorService executor = Executors.newFixedThreadPool(10);
    List<Future<Long>> futures = new ArrayList<>();

    try {
        for (int i = 0; i < numberOfDecrements; i++) {
            futures.add(executor.submit(() -> store.decrement("counter")));
        }

        List<Long> results = new ArrayList<>();

        for (Future<Long> future : futures) {
            results.add(future.get());
        }

        assertEquals(100, results.size());
        assertEquals(100, results.stream().distinct().count());

        assertEquals(
                -100L,
                results.stream().mapToLong(Long::longValue).min().orElse(0L)
        );

        assertEquals("-100", store.get("counter"));

    } finally {
        executor.shutdownNow();
    }
}

@Test
void shouldHandleConcurrentIncrementsAndDecrements() throws Exception {
    int operations = 100;

    ExecutorService executor = Executors.newFixedThreadPool(10);
    CountDownLatch startSignal = new CountDownLatch(1);

    List<Future<?>> futures = new ArrayList<>();

    try {
        store.set("counter", "0");

        for (int i = 0; i < operations; i++) {
            futures.add(executor.submit(() -> {
                startSignal.await();
                store.increment("counter");
                return null;
            }));

            futures.add(executor.submit(() -> {
                startSignal.await();
                store.decrement("counter");
                return null;
            }));
        }

        // Release all submitted tasks together.
        startSignal.countDown();

        for (Future<?> future : futures) {
            future.get();
        }

        assertEquals("0", store.get("counter"));

    } finally {
        executor.shutdownNow();
    }
}

@Test
void shouldHandleConcurrentOperationsOnDifferentKeys() throws Exception {
    int numberOfKeys = 10;
    int operationsPerKey = 100;

    ExecutorService executor = Executors.newFixedThreadPool(10);
    List<Future<?>> futures = new ArrayList<>();

    try {
        for (int key = 0; key < numberOfKeys; key++) {
            String keyName = "counter:" + key;

            for (int i = 0; i < operationsPerKey; i++) {
                futures.add(executor.submit(() -> store.increment(keyName)));
            }
        }

        for (Future<?> future : futures) {
            future.get();
        }

        for (int key = 0; key < numberOfKeys; key++) {
            assertEquals(
                    "100",
                    store.get("counter:" + key),
                    "Incorrect value for counter:" + key
            );
        }

    } finally {
        executor.shutdownNow();
    }
}

@Test
void ttlShouldReturnMinusTwoForMissingKey() {
    assertEquals(-2L, store.ttl("missing"));
}

@Test
void ttlShouldReturnMinusOneForKeyWithoutExpiration() {
    store.set("name", "Elysium");

    assertEquals(-1L, store.ttl("name"));
}

@Test
void ttlShouldReturnRemainingSeconds() {
    store.set("name", "Elysium");
    store.expire("name", 60);

    long ttl = store.ttl("name");

    assertTrue(ttl >= 58 && ttl <= 60);
}

@Test
void ttlShouldReturnMinusTwoForExpiredKey() {
    store.set("name", "Elysium");
    store.expire("name", 0);

    assertEquals(-2L, store.ttl("name"));
    assertFalse(store.exists("name"));
}

@Test
void getShouldRemoveExpiredKey() {
    store.set("name", "Elysium");
    store.expire("name", 0);

    assertNull(store.get("name"));
    assertFalse(store.exists("name"));
}

@Test
void incrementShouldTreatExpiredKeyAsMissing() {
    store.set("counter", "100");
    store.expire("counter", 0);

    assertEquals(1L, store.increment("counter"));
    assertEquals("1", store.get("counter"));
}

@Test
void setShouldReplaceExpiredKey() {
    store.set("name", "OldValue");
    store.expire("name", 0);

    store.set("name", "NewValue");

    assertEquals("NewValue", store.get("name"));
}

@Test
void expireShouldReturnZeroForAlreadyExpiredKey() {
    store.set("name", "Elysium");
    store.expire("name", 0);

    assertEquals(0L, store.expire("name", 60));
    assertFalse(store.exists("name"));
}

@Test
void purgeExpiredEntriesShouldRemoveExpiredKeys() {
    MemoryStore store = new MemoryStore();

    store.set("expired", "value");
    store.set("active", "value");

    store.expire("expired", 0);

    int removed = store.purgeExpiredEntries();

    assertEquals(1, removed);
    assertFalse(store.exists("expired"));
    assertTrue(store.exists("active"));
}


@Test
void expiredListShouldBehaveAsMissing() {
    store.rpush("list", List.of("one", "two"));
    store.expire("list", 0);

    assertEquals(List.of(), store.lrange("list", 0, -1));
    assertEquals(0L, store.llen("list"));
    assertFalse(store.exists("list"));
}

@Test
void expiredSetShouldBehaveAsMissing() {
    store.sadd("set", List.of("one", "two"));
    store.expire("set", 0);

    assertEquals(List.of(), store.smembers("set"));
    assertFalse(store.sismember("set", "one"));
    assertFalse(store.exists("set"));
}

@Test
void expiredHashShouldBehaveAsMissing() {
    store.hset("hash", "name", "Elysium");
    store.expire("hash", 0);

    assertNull(store.hget("hash", "name"));
    assertTrue(store.hgetall("hash").isEmpty());
    assertFalse(store.exists("hash"));
}


@Test
void listMutationShouldPreserveExpiration() {
    store.rpush("list", List.of("one"));
    store.expire("list", 60);

    store.lpush("list", List.of("two"));

    assertTrue(store.ttl("list") > 0);
    assertTrue(store.ttl("list") <= 60);
}

@Test
void setMutationShouldPreserveExpiration() {
    store.sadd("set", List.of("one"));
    store.expire("set", 60);

    store.sadd("set", List.of("two"));

    assertTrue(store.ttl("set") > 0);
    assertTrue(store.ttl("set") <= 60);
}

@Test
void hashMutationShouldPreserveExpiration() {
    store.hset("hash", "name", "Elysium");
    store.expire("hash", 60);

    store.hset("hash", "version", "1.0");

    assertTrue(store.ttl("hash") > 0);
    assertTrue(store.ttl("hash") <= 60);
}

@Test
void incrementShouldPreserveExpiration() {
    store.set("counter", "10");
    store.expire("counter", 60);

    store.increment("counter");

    assertTrue(store.ttl("counter") > 0);
    assertTrue(store.ttl("counter") <= 60);
}


@Test
void expireShouldResetExistingExpiration() {
    store.set("name", "Elysium");

    store.expire("name", 2);
    store.expire("name", 60);

    assertTrue(store.ttl("name") >= 58);
}

@Test
void setShouldClearExistingExpiration() {
    store.set("name", "Elysium");
    store.expire("name", 60);

    store.set("name", "NewValue");

    assertEquals("NewValue", store.get("name"));
    assertEquals(-1L, store.ttl("name"));
}


@Test
void lpushShouldRecreateExpiredList() {
    store.rpush("list", List.of("old"));
    store.expire("list", 0);

    assertEquals(1L, store.lpush("list", List.of("new")));
    assertEquals(List.of("new"), store.lrange("list", 0, -1));
    assertEquals(-1L, store.ttl("list"));
}

@Test
void saddShouldRecreateExpiredSet() {
    store.sadd("set", List.of("old"));
    store.expire("set", 0);

    assertEquals(1L, store.sadd("set", List.of("new")));
    assertEquals(List.of("new"), store.smembers("set"));
    assertEquals(-1L, store.ttl("set"));
}

@Test
void hsetShouldRecreateExpiredHash() {
    store.hset("hash", "old", "value");
    store.expire("hash", 0);

    assertEquals(1L, store.hset("hash", "new", "value"));
    assertNull(store.hget("hash", "old"));
    assertEquals("value", store.hget("hash", "new"));
    assertEquals(-1L, store.ttl("hash"));
}


@Test
void cleanupShouldNotRemoveReplacedEntry() {
    store.set("session", "old");
    store.expire("session", 0);

    Entry expiredEntry = new Entry(
            new StringValue("old"),
            System.currentTimeMillis() - 1000
    );

    store.set("session", "new");

    assertFalse(
            store.removeIfUnchangedAndExpired("session", expiredEntry)
    );

    assertEquals("new", store.get("session"));
}

@Test
void totalKeyCountShouldReturnZeroForEmptyStore() {
    assertEquals(0L, store.getTotalKeyCount());
}

@Test
void totalKeyCountShouldCountStoredKeys() {
    store.set("name", "Elysium");
    store.set("version", "1.0");

    assertEquals(2L, store.getTotalKeyCount());
}

@Test
void totalKeyCountShouldExcludeExpiredKeys() {
    store.set("active", "value");
    store.set("expired", "value");
    store.expire("expired", 0);

    assertEquals(1L, store.getTotalKeyCount());
}

@Test
void estimatedMemoryUsageShouldReturnZeroForEmptyStore() {
    assertEquals(0L, store.getEstimatedMemoryUsageBytes());
}

@Test
void estimatedMemoryUsageShouldIncludeKeyAndStringValueBytes() {
    store.set("key", "value");

    long expected = "key".getBytes(java.nio.charset.StandardCharsets.UTF_8).length
            + "value".getBytes(java.nio.charset.StandardCharsets.UTF_8).length;

    assertEquals(expected, store.getEstimatedMemoryUsageBytes());
}

@Test
void estimatedMemoryUsageShouldUpdateWhenValueIsOverwritten() {
    store.set("key", "old");
    store.set("key", "new-value");

    long expected = "key".getBytes(java.nio.charset.StandardCharsets.UTF_8).length
            + "new-value".getBytes(java.nio.charset.StandardCharsets.UTF_8).length;

    assertEquals(expected, store.getEstimatedMemoryUsageBytes());
}

@Test
void estimatedMemoryUsageShouldExcludeExpiredKeys() {
    store.set("active", "value");
    store.set("expired", "large-value");
    store.expire("expired", 0);

    long expected = "active".getBytes(java.nio.charset.StandardCharsets.UTF_8).length
            + "value".getBytes(java.nio.charset.StandardCharsets.UTF_8).length;

    assertEquals(expected, store.getEstimatedMemoryUsageBytes());
}


@Test
void setShouldTrackNewKeysInAccessOrder() {
    store.set("A", "one");
    store.set("B", "two");

    assertEquals("A", store.getLeastRecentlyUsedKey());
    assertEquals(2, store.getTrackedKeyCount());
}

@Test
void setShouldMoveOverwrittenKeyToMostRecentlyUsedPosition() {
    store.set("A", "one");
    store.set("B", "two");

    store.set("A", "updated");

    assertEquals("B", store.getLeastRecentlyUsedKey());
    assertEquals(2, store.getTrackedKeyCount());
}

@Test
void successfulGetShouldMoveKeyToMostRecentlyUsedPosition() {
    store.set("A", "one");
    store.set("B", "two");

    store.get("A");

    assertEquals("B", store.getLeastRecentlyUsedKey());
}

@Test
void missingGetShouldNotChangeAccessOrder() {
    store.set("A", "one");
    store.set("B", "two");

    assertNull(store.get("missing"));

    assertEquals("A", store.getLeastRecentlyUsedKey());
}

@Test
void deleteShouldRemoveKeyFromAccessTracking() {
    store.set("A", "one");
    store.set("B", "two");

    store.delete("A");

    assertEquals("B", store.getLeastRecentlyUsedKey());
    assertEquals(1, store.getTrackedKeyCount());
}

@Test
void getShouldRemoveExpiredKeyFromAccessTracking() {
    store.set("A", "one");
    store.set("B", "two");
    store.expire("A", 0);

    assertNull(store.get("A"));

    assertEquals("B", store.getLeastRecentlyUsedKey());
    assertEquals(1, store.getTrackedKeyCount());
}

@Test
void purgeExpiredEntriesShouldRemoveExpiredKeysFromAccessTracking() {
    store.set("A", "one");
    store.set("B", "two");
    store.expire("A", 0);

    assertEquals(1, store.purgeExpiredEntries());

    assertEquals("B", store.getLeastRecentlyUsedKey());
    assertEquals(1, store.getTrackedKeyCount());
}

@Test
void monitoringOperationsShouldNotChangeAccessOrder() {
    store.set("A", "one");
    store.set("B", "two");

    store.get("A");
    assertEquals("B", store.getLeastRecentlyUsedKey());

    store.getTotalKeyCount();
    store.getEstimatedMemoryUsageBytes();
    store.getKeySnapshot();

    assertEquals("B", store.getLeastRecentlyUsedKey());
    assertEquals(2, store.getTrackedKeyCount());
}

@Test
void shouldEvictLeastRecentlyUsedKeyWhenCapacityExceeded() {
    MemoryStore limitedStore =
            new MemoryStore(new MemoryConfig(8));

    limitedStore.set("A", "one"); // 4 bytes
    limitedStore.set("B", "two"); // 4 bytes

    limitedStore.get("A"); // A becomes most recently used

    limitedStore.set("C", "new"); // Must evict B

    assertEquals("one", limitedStore.get("A"));
    assertNull(limitedStore.get("B"));
    assertEquals("new", limitedStore.get("C"));

    assertEquals(1L, limitedStore.getEvictedKeyCount());
    assertEquals(2, limitedStore.getTrackedKeyCount());
}

@Test
void shouldProtectUpdatedKeyDuringEviction() {
    MemoryStore limitedStore =
            new MemoryStore(new MemoryConfig(8));

    limitedStore.set("A", "one");
    limitedStore.set("B", "two");

    limitedStore.set("A", "123456");

    assertEquals("123456", limitedStore.get("A"));
    assertNull(limitedStore.get("B"));

    assertEquals(1L, limitedStore.getEvictedKeyCount());
}

@Test
void expiredKeyRemovalShouldNotIncrementEvictionCount() {
    MemoryStore limitedStore =
            new MemoryStore(new MemoryConfig(8));

    limitedStore.set("A", "one");
    limitedStore.set("B", "two");

    limitedStore.expire("A", 0);

    limitedStore.set("C", "new");

    assertFalse(limitedStore.exists("A"));
    assertTrue(limitedStore.exists("B"));
    assertTrue(limitedStore.exists("C"));

    assertEquals(0L, limitedStore.getEvictedKeyCount());
}

@Test
void shouldRejectEntryLargerThanMaximumMemory() {
    MemoryStore limitedStore =
            new MemoryStore(new MemoryConfig(8));

    limitedStore.set("A", "one");

    assertThrows(
            IllegalStateException.class,
            () -> limitedStore.set("B", "12345678")
    );

    assertEquals("one", limitedStore.get("A"));
    assertFalse(limitedStore.exists("B"));
    assertEquals(0L, limitedStore.getEvictedKeyCount());
}



@Test
void failedWriteShouldNotPartiallyEvictExistingKeys() {
    MemoryStore limitedStore =
            new MemoryStore(new MemoryConfig(12));

    limitedStore.set("A", "one"); // 4 bytes
    limitedStore.set("B", "two"); // 4 bytes

    // Entry size = 13 bytes: key (1) + value (12).
    // It exceeds the configured limit of 12 bytes.
    assertThrows(
            IllegalStateException.class,
            () -> limitedStore.set("C", "123456789012")
    );

    assertEquals("one", limitedStore.get("A"));
    assertEquals("two", limitedStore.get("B"));
    assertFalse(limitedStore.exists("C"));

    assertEquals(0L, limitedStore.getEvictedKeyCount());
    assertEquals(2, limitedStore.getTotalKeyCount());
}


@Test
void normalDeleteShouldNotIncrementEvictionCount() {
    MemoryStore limitedStore =
            new MemoryStore(new MemoryConfig(8));

    limitedStore.set("A", "one");
    limitedStore.set("B", "two");

    limitedStore.delete("A");

    assertFalse(limitedStore.exists("A"));
    assertTrue(limitedStore.exists("B"));
    assertEquals(0L, limitedStore.getEvictedKeyCount());
}


}