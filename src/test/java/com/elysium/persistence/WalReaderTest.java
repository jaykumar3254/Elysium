
package com.elysium.persistence;

import com.elysium.model.StringValue;
import com.elysium.storage.Entry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WalReaderTest {

    @TempDir
    Path tempDir;

    private byte[] payload(String key, String value)
            throws IOException {

        WalTransaction transaction = new WalTransaction(List.of(
                WalTransaction.put(
                        key,
                        new Entry(new StringValue(value))
                )
        ));

        return WalTransactionCodec.encode(transaction);
    }

    private Path createWal(String filename) throws IOException {

        Path file = tempDir.resolve(filename);

        try (WalWriter writer = new WalWriter(file)) {
            writer.append(payload("key1", "value1"));
            writer.append(payload("key2", "value2"));
        }

        return file;
    }

    @Test
    void shouldReadAllCompleteRecordsInSequenceOrder()
            throws IOException {

        Path file = createWal("valid.wal");

        WalReadResult result = WalReader.read(file);

        assertEquals(2, result.getRecords().size());
        assertEquals(1, result.getRecords().get(0).getSequenceNumber());
        assertEquals(2, result.getRecords().get(1).getSequenceNumber());

        assertEquals(0L, result.getRecords().get(0).getFileOffset());
        assertTrue(
                result.getRecords().get(1).getFileOffset() > 0
        );

        assertEquals(2L, result.getLastSequenceNumber());
        assertFalse(result.hasIncompleteTail());
        assertEquals(
                Files.size(file),
                result.getValidBytes()
        );
    }

    @Test
    void shouldReadEmptyWal() throws IOException {

        Path file = tempDir.resolve("empty.wal");
        Files.createFile(file);

        WalReadResult result = WalReader.read(file);

        assertTrue(result.getRecords().isEmpty());
        assertEquals(0L, result.getValidBytes());
        assertEquals(0L, result.getLastSequenceNumber());
        assertFalse(result.hasIncompleteTail());
    }

    @Test
    void shouldReportIncompleteTrailingHeaderWithoutModifyingFile()
            throws IOException {

        Path file = createWal("partial-header.wal");

        long validSize = Files.size(file);

        Files.write(
                file,
                new byte[] { 0x45, 0x4C, 0x59 },
                StandardOpenOption.APPEND
        );

        long originalSize = Files.size(file);

        WalReadResult result = WalReader.read(file);

        assertEquals(2, result.getRecords().size());
        assertTrue(result.hasIncompleteTail());
        assertEquals(validSize, result.getValidBytes());
        assertEquals(
                validSize,
                result.getIncompleteTailOffset().orElseThrow()
        );

        assertEquals(originalSize, Files.size(file));
    }

    @Test
    void shouldReportTruncatedFinalRecord()
            throws IOException {

        Path file = createWal("partial-record.wal");

        long originalSize = Files.size(file);

        try (var channel = java.nio.channels.FileChannel.open(
                file,
                StandardOpenOption.WRITE
        )) {
            channel.truncate(originalSize - 2);
        }

        WalReadResult result = WalReader.read(file);

        assertEquals(1, result.getRecords().size());
        assertTrue(result.hasIncompleteTail());
        assertEquals(
                result.getRecords().get(0).getSequenceNumber(),
                1L
        );
    }

    @Test
    void shouldRejectCorruptedRecord()
            throws IOException {

        Path file = createWal("corrupted.wal");

        byte[] bytes = Files.readAllBytes(file);

        // Corrupt the first record's payload.
        bytes[21 + 1] ^= 0x01;

        Files.write(file, bytes);

        assertThrows(
                IOException.class,
                () -> WalReader.read(file)
        );
    }

    @Test
    void shouldRejectInvalidSignature()
            throws IOException {

        Path file = createWal("invalid-signature.wal");

        byte[] bytes = Files.readAllBytes(file);
        bytes[0] ^= 0x01;

        Files.write(file, bytes);

        assertThrows(
                IOException.class,
                () -> WalReader.read(file)
        );
    }

    @Test
    void shouldRejectMissingWalFile() {

        Path file = tempDir.resolve("missing.wal");

        assertThrows(
                IOException.class,
                () -> WalReader.read(file)
        );
    }

    @Test
    void shouldRejectNullPath() {

        assertThrows(
                IllegalArgumentException.class,
                () -> WalReader.read(null)
        );
    }
}
