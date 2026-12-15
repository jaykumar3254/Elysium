
package com.elysium.storage;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ExpirationWorker implements AutoCloseable {

    private final MemoryStore memoryStore;
    private final long intervalMillis;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean started = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public ExpirationWorker(MemoryStore memoryStore, long intervalMillis) {
        this.memoryStore = Objects.requireNonNull(
                memoryStore, "MemoryStore cannot be null");

        if (intervalMillis <= 0) {
            throw new IllegalArgumentException(
                    "Interval must be greater than zero");
        }

        this.intervalMillis = intervalMillis;

        this.scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "elysium-expiration-worker");
            thread.setDaemon(true);
            return thread;
        });
    }

    public synchronized void start() {
        if (closed.get()) {
            throw new IllegalStateException(
                    "ExpirationWorker is already closed");
        }

        if (!started.compareAndSet(false, true)) {
            return;
        }

        scheduler.scheduleAtFixedRate(() -> {
            try {
                int removed = memoryStore.purgeExpiredEntries();

                if (removed > 0) {
                    System.out.println(
                            "Expiration worker removed "
                                    + removed + " expired keys.");
                }
            } catch (RuntimeException e) {
                System.err.println(
                        "Expiration worker error: " + e.getMessage());
            }
        }, intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public synchronized void close() {
        if (closed.compareAndSet(false, true)) {
            scheduler.shutdownNow();
        }
    }
}
