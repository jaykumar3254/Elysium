
package com.elysium.storage;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ExpirationWorkerTest {

    @Test
    void workerShouldAutomaticallyRemoveExpiredKeys()
            throws InterruptedException {

        MemoryStore store = new MemoryStore();
        store.set("temporary", "value");
        store.expire("temporary", 0);

        try (ExpirationWorker worker =
                     new ExpirationWorker(store, 50)) {

            worker.start();

            long deadline = System.nanoTime()
                    + 2_000_000_000L;

            while (store.exists("temporary")
                    && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }

            assertFalse(store.exists("temporary"));
        }
    }

    @Test
    void workerShouldAllowRepeatedStartCalls() {
        MemoryStore store = new MemoryStore();

        try (ExpirationWorker worker =
                     new ExpirationWorker(store, 50)) {

            worker.start();
            worker.start();

            assertTrue(true);
        }
    }
    @Test
void startShouldThrowWhenWorkerIsAlreadyClosed() {
    MemoryStore store = new MemoryStore();

    ExpirationWorker worker = new ExpirationWorker(store, 50);
    worker.close();

    assertThrows(
            IllegalStateException.class,
            worker::start
    );
}

@Test
void closeShouldBeIdempotent() {
    MemoryStore store = new MemoryStore();

    ExpirationWorker worker = new ExpirationWorker(store, 50);

    assertDoesNotThrow(() -> {
        worker.start();
        worker.close();
        worker.close();
    });
}
}
