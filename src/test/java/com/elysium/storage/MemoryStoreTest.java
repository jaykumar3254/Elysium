
package com.elysium.storage;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import static org.junit.jupiter.api.Assertions.*;

class MemoryStoreTest {

    private MemoryStore store;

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

}
