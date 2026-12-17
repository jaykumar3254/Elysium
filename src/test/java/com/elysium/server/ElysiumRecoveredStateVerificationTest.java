package com.elysium.server;

import com.elysium.command.CommandExecutor;
import com.elysium.monitor.KeyInfo;
import com.elysium.storage.MemoryStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ElysiumRecoveredStateVerificationTest {

    @TempDir
    Path tempDir;

    private int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Test
    void shouldMatchExpectedStateAfterSnapshotAndWalRecovery() throws Exception {
        Path snapshotPath = tempDir.resolve("verify.snapshot");
        Path walPath = tempDir.resolve("verify.wal");

        MemoryStore liveStore = new MemoryStore();
        List<KeyInfo> expectedSnapshot;
        long expectedKeyCount;

        try (ElysiumServer server = new ElysiumServer(
                findFreePort(), 0, new CommandExecutor(liveStore), snapshotPath, walPath)) {
            server.start();
            CommandExecutor exec = server.getExecutor();

            // Phase 1: Baseline mutations before snapshot
            exec.execute("SET app elysium");
            exec.execute("SET version 1");
            exec.execute("SET obsolete old");
            exec.execute("INCR hits");
            exec.execute("RPUSH queue job1 job2 job3");
            exec.execute("SADD roles admin user");
            exec.execute("HSET config host localhost");
            exec.execute("HSET config port 6379");

            server.saveSnapshot();

            // Phase 2: Post-snapshot mutations captured in WAL
            exec.execute("SET version 2");
            exec.execute("DEL obsolete");
            exec.execute("INCR hits");
            exec.execute("INCR hits");
            exec.execute("LPOP queue");
            exec.execute("SREM roles user");
            exec.execute("SADD roles dev");
            exec.execute("HSET config port 6380");

            expectedKeyCount = liveStore.getTotalKeyCount();
            expectedSnapshot = liveStore.getKeySnapshot();
        }

        // Restart from scratch using only persisted snapshot + WAL
        MemoryStore recoveredStore = new MemoryStore();
        try (ElysiumServer restarted = new ElysiumServer(
                findFreePort(), 0, new CommandExecutor(recoveredStore), snapshotPath, walPath)) {
            restarted.start();

            assertEquals(expectedKeyCount, recoveredStore.getTotalKeyCount());

            Map<String, KeyInfo> expectedByKey = expectedSnapshot.stream()
                    .collect(Collectors.toMap(KeyInfo::key, k -> k));
            Map<String, KeyInfo> actualByKey = recoveredStore.getKeySnapshot().stream()
                    .collect(Collectors.toMap(KeyInfo::key, k -> k));

            assertEquals(expectedByKey.keySet(), actualByKey.keySet());

            for (String key : expectedByKey.keySet()) {
                KeyInfo expected = expectedByKey.get(key);
                KeyInfo actual = actualByKey.get(key);

                assertEquals(expected.type(), actual.type(), "Type mismatch for key: " + key);
                assertEquals(expected.value(), actual.value(), "Value mismatch for key: " + key);
            }
        }
    }
}