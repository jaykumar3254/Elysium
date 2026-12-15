package com.elysium.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class DataTypeIntegrationTest {

    private MemoryStore store;

    @BeforeEach
    void setUp() {
        store = new MemoryStore();
    }

    @Test
    void shouldSupportAllDataTypesIndependently() {
        store.set("string", "Elysium");

        store.lpush("list", List.of("Java", "Redis"));
        store.sadd("set", List.of("Java", "Python"));
        store.hset("hash", "name", "Elysium");

        assertEquals("Elysium", store.get("string"));
        assertEquals(List.of("Redis", "Java"), store.lrange("list", 0, -1));
        assertEquals(List.of("Java", "Python"), store.smembers("set"));
        assertEquals("Elysium", store.hget("hash", "name"));

        assertTrue(store.exists("string"));
        assertTrue(store.exists("list"));
        assertTrue(store.exists("set"));
        assertTrue(store.exists("hash"));
    }

    @Test
    void shouldRejectWrongTypeOperationsAcrossDataTypes() {
        store.set("string", "value");
        store.lpush("list", List.of("value"));
        store.sadd("set", List.of("value"));
        store.hset("hash", "field", "value");

        assertThrows(IllegalStateException.class,
                () -> store.lpush("string", List.of("x")));

        assertThrows(IllegalStateException.class,
                () -> store.sadd("list", List.of("x")));

        assertThrows(IllegalStateException.class,
                () -> store.hset("set", "field", "x"));

        assertThrows(IllegalStateException.class,
                () -> store.get("hash"));
    }

    @Test
    void shouldPreserveAllListElementsDuringConcurrentPushAndPop()
            throws Exception {

        int threadCount = 4;
        int operationsPerThread = 250;
        int totalPushes = threadCount * operationsPerThread;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount * 2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> popResults = new ArrayList<>();

        try {
            List<Future<?>> tasks = new ArrayList<>();

            for (int thread = 0; thread < threadCount; thread++) {
                final int threadId = thread;

                tasks.add(executor.submit(() -> {
                    start.await();

                    for (int i = 0; i < operationsPerThread; i++) {
                        store.rpush(
                                "concurrent-list",
                                List.of(threadId + "-" + i)
                        );
                    }

                    return null;
                }));
            }

            for (int thread = 0; thread < threadCount; thread++) {
                popResults.add(executor.submit(() -> {
                    start.await();

                    int popped = 0;

                    for (int i = 0; i < operationsPerThread; i++) {
                        if (store.lpop("concurrent-list") != null) {
                            popped++;
                        }
                    }

                    return popped;
                }));
            }

            start.countDown();

            for (Future<?> task : tasks) {
                task.get();
            }

            int totalPopped = 0;

            for (Future<Integer> result : popResults) {
                totalPopped += result.get();
            }

            assertEquals(
                    totalPushes,
                    totalPopped + store.llen("concurrent-list")
            );

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldKeepSetAndHashKeysConsistentDuringConcurrentMutations()
            throws Exception {

        int threadCount = 4;
        int operationsPerThread = 250;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<?>> tasks = new ArrayList<>();

            for (int thread = 0; thread < threadCount; thread++) {
                final int threadId = thread;

                tasks.add(executor.submit(() -> {
                    start.await();

                    for (int i = 0; i < operationsPerThread; i++) {
                        store.sadd("shared-set", List.of("member"));
                        store.srem("shared-set", List.of("member"));

                        String field = "field-" + threadId + "-" + i;
                        store.hset("shared-hash", field, "value");
                        store.hdel("shared-hash", field);
                    }

                    return null;
                }));
            }

            start.countDown();

            for (Future<?> task : tasks) {
                task.get();
            }

            assertEquals(
                    store.smembers("shared-set").isEmpty(),
                    !store.exists("shared-set")
            );

            assertEquals(
                    store.hgetall("shared-hash").isEmpty(),
                    !store.exists("shared-hash")
            );

        } finally {
            executor.shutdownNow();
        }
    }
}