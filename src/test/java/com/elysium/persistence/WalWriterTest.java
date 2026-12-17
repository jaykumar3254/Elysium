package com.elysium.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Field;
import java.nio.channels.FileChannel;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class WalWriterTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldAppendTransactionAndReturnSequence()
            throws IOException {

        Path file = tempDir.resolve("test.wal");

        try (WalWriter writer = new WalWriter(file)) {

            assertEquals(1, writer.append(
                    "first".getBytes()
            ));

            assertEquals(2, writer.append(
                    "second".getBytes()
            ));

            assertEquals(2, writer.getLastSequenceNumber());
        }

        assertTrue(Files.size(file) > 0);
    }

    @Test
    void shouldContinueSequenceAfterReopening()
            throws IOException {

        Path file = tempDir.resolve("reopen.wal");

        try (WalWriter writer = new WalWriter(file)) {
            assertEquals(1, writer.append(
                    "one".getBytes()
            ));
        }

        try (WalWriter writer = new WalWriter(file)) {

            assertEquals(1, writer.getLastSequenceNumber());

            assertEquals(2, writer.append(
                    "two".getBytes()
            ));
        }
    }

    @Test
    void shouldCreateParentDirectories()
            throws IOException {

        Path file = tempDir
                .resolve("nested")
                .resolve("wal")
                .resolve("elysium.wal");

        try (WalWriter writer = new WalWriter(file)) {

            assertEquals(1, writer.append(
                    "data".getBytes()
            ));
        }

        assertTrue(Files.exists(file));
    }

    @Test
    void shouldRejectNullPayload() throws IOException {

        Path file = tempDir.resolve("null.wal");

        try (WalWriter writer = new WalWriter(file)) {

            assertThrows(
                    NullPointerException.class,
                    () -> writer.append(null)
            );

            assertEquals(0, writer.getLastSequenceNumber());
        }
    }

    @Test
    void shouldRejectCorruptedExistingWal()
            throws IOException {

        Path file = tempDir.resolve("corrupted.wal");

        try (WalWriter writer = new WalWriter(file)) {
            writer.append("original".getBytes());
        }

        byte[] bytes = Files.readAllBytes(file);

        // Corrupt a byte in the transaction payload.
        bytes[WalHeaderSize() + 1] ^= 0x01;

        Files.write(file, bytes);

        assertThrows(
                IOException.class,
                () -> new WalWriter(file)
        );
    }

    @Test
    void shouldRejectIncompleteTrailingRecord()
            throws IOException {

        Path file = tempDir.resolve("incomplete.wal");

        try (WalWriter writer = new WalWriter(file)) {
            writer.append("complete".getBytes());
        }

        Files.write(
                file,
                new byte[]{0x45, 0x4C, 0x59},
                java.nio.file.StandardOpenOption.APPEND
        );

        assertThrows(
                IOException.class,
                () -> new WalWriter(file)
        );
    }

    @Test
    void shouldRejectAppendAfterClose()
            throws IOException {

        Path file = tempDir.resolve("closed.wal");

        WalWriter writer = new WalWriter(file);
        writer.close();

        assertThrows(
                IOException.class,
                () -> writer.append("data".getBytes())
        );
    }

    private int WalHeaderSize() {
        return Integer.BYTES
                + Integer.BYTES
                + Long.BYTES
                + Byte.BYTES
                + Integer.BYTES;
    }

    @Test
void shouldAssignUniqueSequentialSequencesToConcurrentAppends()
        throws Exception {

    Path file = tempDir.resolve("concurrent.wal");

    int taskCount = 100;

    Set<Long> sequences = ConcurrentHashMap.newKeySet();

    ExecutorService executor =
            Executors.newFixedThreadPool(10);

    CountDownLatch start = new CountDownLatch(1);

    try (WalWriter writer = new WalWriter(file)) {

        List<Future<?>> futures = new java.util.ArrayList<>();

        for (int i = 0; i < taskCount; i++) {

            final int taskId = i;

            futures.add(executor.submit(() -> {
                start.await();

                long sequence = writer.append(
                        ("transaction-" + taskId).getBytes(
                                java.nio.charset.StandardCharsets.UTF_8
                        )
                );

                assertTrue(sequences.add(sequence));

                return null;
            }));
        }

        start.countDown();

        for (Future<?> future : futures) {
            future.get(10, TimeUnit.SECONDS);
        }

        assertEquals(taskCount, sequences.size());

        for (long sequence = 1; sequence <= taskCount; sequence++) {
            assertTrue(sequences.contains(sequence));
        }

        assertEquals(taskCount, writer.getLastSequenceNumber());

    } finally {
        executor.shutdownNow();
    }
}
@Test
void shouldRejectFurtherWritesAfterIoFailure()
        throws Exception {

    Path file = tempDir.resolve("failed.wal");

    try (WalWriter writer = new WalWriter(file)) {

        Field channelField =
                WalWriter.class.getDeclaredField("channel");

        channelField.setAccessible(true);

        FileChannel channel =
                (FileChannel) channelField.get(writer);

        // Simulate an underlying channel failure.
        channel.close();

        assertThrows(
                IOException.class,
                () -> writer.append("first".getBytes())
        );

        assertThrows(
                IOException.class,
                () -> writer.append("second".getBytes())
        );
    }
}
}