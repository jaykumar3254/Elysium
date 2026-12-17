package com.elysium.server;

import com.elysium.command.CommandExecutor;
import com.elysium.storage.MemoryStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElysiumServerWalRecoveryTest {

    @TempDir
    Path tempDir;

    private int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Test
    void shouldRecoverMutationsFromWalWithoutSnapshot() throws Exception {
        Path snapshotPath = tempDir.resolve("recovery.snapshot");
        Path walPath = tempDir.resolve("recovery.wal");

        // First server session: perform mutations without saving a snapshot
        try (ElysiumServer server = new ElysiumServer(
                findFreePort(), 0, new CommandExecutor(new MemoryStore()), snapshotPath, walPath)) {
            server.start();
            CommandExecutor exec = server.getExecutor();

            exec.execute("SET user Alice");
            exec.execute("SET temp remove-me");
            exec.execute("DEL temp");
            exec.execute("INCR counter");
            exec.execute("INCR counter");
            exec.execute("RPUSH items a b");
            exec.execute("SADD tags java redis");
            exec.execute("HSET profile role engineer");
        }

        // Second server session: simulate restart with fresh MemoryStore
        MemoryStore recoveredStore = new MemoryStore();
        try (ElysiumServer restarted = new ElysiumServer(
                findFreePort(), 0, new CommandExecutor(recoveredStore), snapshotPath, walPath)) {
            restarted.start();

            assertEquals("Alice", recoveredStore.get("user"));
            assertNull(recoveredStore.get("temp"));
            assertEquals("2", recoveredStore.get("counter"));
            assertEquals(List.of("a", "b"), recoveredStore.lrange("items", 0, -1));
            assertTrue(recoveredStore.sismember("tags", "java"));
            assertTrue(recoveredStore.sismember("tags", "redis"));
            assertEquals(Map.of("role", "engineer"), recoveredStore.hgetall("profile"));
        }
    }

    @Test
    void shouldRecoverSnapshotFollowedBySubsequentWalMutations() throws Exception {
        Path snapshotPath = tempDir.resolve("combined.snapshot");
        Path walPath = tempDir.resolve("combined.wal");

        // First session: write baseline data, checkpoint to snapshot, then mutate again
        try (ElysiumServer server = new ElysiumServer(
                findFreePort(), 0, new CommandExecutor(new MemoryStore()), snapshotPath, walPath)) {
            server.start();
            CommandExecutor exec = server.getExecutor();

            exec.execute("SET base v1");
            exec.execute("SET deleteAfterSnapshot gone");
            server.saveSnapshot();

            // Post-snapshot mutations go into the new WAL
            exec.execute("SET base v2");
            exec.execute("SET postSnap yes");
            exec.execute("DEL deleteAfterSnapshot");
        }

        // Second session: restores snapshot, then replays WAL on top
        MemoryStore recoveredStore = new MemoryStore();
        try (ElysiumServer restarted = new ElysiumServer(
                findFreePort(), 0, new CommandExecutor(recoveredStore), snapshotPath, walPath)) {
            restarted.start();

            assertEquals("v2", recoveredStore.get("base"));
            assertEquals("yes", recoveredStore.get("postSnap"));
            assertFalse(recoveredStore.exists("deleteAfterSnapshot"));
        }
    }

    @Test
    void shouldSkipExpiredKeysDuringWalReplay() throws Exception {
        Path snapshotPath = tempDir.resolve("ttl.snapshot");
        Path walPath = tempDir.resolve("ttl.wal");

        try (ElysiumServer server = new ElysiumServer(
                findFreePort(), 0, new CommandExecutor(new MemoryStore()), snapshotPath, walPath)) {
            server.start();
            CommandExecutor exec = server.getExecutor();

            exec.execute("SET persistent keep");
            exec.execute("SET shortLived expireSoon");
            exec.execute("EXPIRE shortLived 1");
        }

        Thread.sleep(1200);

        MemoryStore recoveredStore = new MemoryStore();
        try (ElysiumServer restarted = new ElysiumServer(
                findFreePort(), 0, new CommandExecutor(recoveredStore), snapshotPath, walPath)) {
            restarted.start();

            assertEquals("keep", recoveredStore.get("persistent"));
            assertNull(recoveredStore.get("shortLived"));
        }
    }
}