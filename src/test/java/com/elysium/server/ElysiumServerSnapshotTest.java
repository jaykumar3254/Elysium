
package com.elysium.server;

import com.elysium.command.CommandExecutor;
import com.elysium.persistence.SnapshotManager;
import com.elysium.storage.MemoryStore;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ElysiumServerSnapshotTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldRestoreSnapshotBeforeServerStarts() throws Exception {
        Path snapshotPath = tempDir.resolve("valid.snapshot");

        MemoryStore originalStore = new MemoryStore();
        originalStore.set("language", "Java");
        originalStore.set("database", "Redis");

        SnapshotManager.save(
                originalStore.createSnapshot(),
                snapshotPath);

        MemoryStore restoredStore = new MemoryStore();

        try (ElysiumServer server = new ElysiumServer(
                availablePort(),
                0,
                new CommandExecutor(restoredStore),
                snapshotPath)) {

            server.start();

            assertEquals("Java", restoredStore.get("language"));
            assertEquals("Redis", restoredStore.get("database"));
            assertTrue(restoredStore.exists("language"));
        }
    }

    @Test
    void shouldStartWithEmptyStoreWhenSnapshotIsMissing()
            throws Exception {

        Path snapshotPath = tempDir.resolve("missing.snapshot");
        MemoryStore store = new MemoryStore();

        try (ElysiumServer server = new ElysiumServer(
                availablePort(),
                0,
                new CommandExecutor(store),
                snapshotPath)) {

            server.start();

            assertEquals(0, store.getTrackedKeyCount());
            assertFalse(store.exists("missing"));
        }
    }

    @Test
    void shouldRejectCorruptedSnapshotDuringStartup()
            throws Exception {

        Path snapshotPath = tempDir.resolve("corrupted.snapshot");

        Files.write(snapshotPath, new byte[] {
                1, 2, 3, 4, 5
        });

        MemoryStore store = new MemoryStore();
        store.set("existing", "value");

        try (ElysiumServer server = new ElysiumServer(
                availablePort(),
                0,
                new CommandExecutor(store),
                snapshotPath)) {

            assertThrows(IOException.class, server::start);

            assertEquals("value", store.get("existing"));
            assertEquals(1, store.getTrackedKeyCount());

            assertThrows(
                    IllegalStateException.class,
                    server::getMonitoringPort);
        }
    }
    @Test
void shouldPersistDataAcrossServerRestart() throws Exception {

    Path snapshotPath = tempDir.resolve("restart.snapshot");

    MemoryStore firstStore = new MemoryStore();

    // First server: write data and save snapshot.
    try (ElysiumServer firstServer = new ElysiumServer(
            availablePort(),
            0,
            new CommandExecutor(firstStore),
            snapshotPath)) {

        firstServer.start();

        firstStore.set("language", "Java");
        firstStore.set("project", "Elysium");
        firstStore.set("version", "1.0");

        firstServer.saveSnapshot();

        assertTrue(Files.exists(snapshotPath));
    }

    // Second server: restore data from the same snapshot.
    MemoryStore secondStore = new MemoryStore();

        try (ElysiumServer secondServer = new ElysiumServer(
                availablePort(),
                0,
                new CommandExecutor(secondStore),
                snapshotPath)) {

            secondServer.start();

            assertEquals("Java", secondStore.get("language"));
            assertEquals("Elysium", secondStore.get("project"));
            assertEquals("1.0", secondStore.get("version"));
            assertEquals(3, secondStore.getTrackedKeyCount());
        }
    }

    private int availablePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
    
}
