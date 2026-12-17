package com.elysium.persistence;

import com.elysium.model.StringValue;
import com.elysium.storage.Entry;
import com.elysium.storage.MemoryStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalCorruptionRecoveryTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldRecoverCompleteRecordsBeforeIncompleteFinalRecord() throws Exception {
        Path walPath = tempDir.resolve("incomplete-tail.wal");

        try (WALManager manager = new WALManager(walPath)) {
            manager.append(WalTransaction.put("k1", new Entry(new StringValue("v1"))));
            manager.append(WalTransaction.put("k2", new Entry(new StringValue("v2"))));
        }

        long validFileSize = Files.size(walPath);

        // Append a valid third record, then truncate it mid-record to simulate a crash during write
        try (WALManager manager = new WALManager(walPath)) {
            manager.append(WalTransaction.put("k3", new Entry(new StringValue("v3"))));
        }

        long truncatedSize = validFileSize + 10; // partial header only
        try (var channel = java.nio.channels.FileChannel.open(walPath, StandardOpenOption.WRITE)) {
            channel.truncate(truncatedSize);
        }

        WalReadResult result = WalReader.read(walPath);
        assertTrue(result.hasIncompleteTail());
        assertEquals(validFileSize, result.getIncompleteTailOffset().getAsLong());
        assertEquals(2, result.getRecords().size());

        MemoryStore store = new MemoryStore();
        int replayed = store.replayWal(result);

        assertEquals(2, replayed);
        assertEquals("v1", store.get("k1"));
        assertEquals("v2", store.get("k2"));
        assertNull(store.get("k3"));
    }

    @Test
    void shouldRejectCorruptedFinalRecordChecksum() throws Exception {
        Path walPath = tempDir.resolve("corrupted-tail.wal");

        try (WALManager manager = new WALManager(walPath)) {
            manager.append(WalTransaction.put("k1", new Entry(new StringValue("v1"))));
            manager.append(WalTransaction.put("k2", new Entry(new StringValue("v2"))));
        }

        byte[] bytes = Files.readAllBytes(walPath);
        // Flip a bit in the final byte (CRC32 checksum)
        bytes[bytes.length - 1] ^= (byte) 0xFF;
        Files.write(walPath, bytes);

        assertThrows(IOException.class, () -> WalReader.read(walPath));
    }
}