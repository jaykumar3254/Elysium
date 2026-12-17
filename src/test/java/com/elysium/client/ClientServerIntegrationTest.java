package com.elysium.client;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.elysium.command.CommandExecutor;
import com.elysium.metrics.MemoryMetrics;
import com.elysium.server.ElysiumServer;
import com.elysium.storage.MemoryStore;

class ClientServerIntegrationTest {

    @TempDir
    Path tempDir;

    private ElysiumServer server;
    private Thread serverThread;
    private int testPort;

    private ElysiumServer newIsolatedServer(int port, String prefix) {
        return new ElysiumServer(
                port,
                0,
                new CommandExecutor(new MemoryStore()),
                tempDir.resolve(prefix + ".snapshot"),
                tempDir.resolve(prefix + ".wal")
        );
    }

    @BeforeEach
    void setUp() throws IOException {
        testPort = findFreePort();
        server = newIsolatedServer(testPort, "main");
        server.start();

        serverThread = new Thread(() -> {
            try {
                server.acceptOneConnection();
            } catch (IOException e) {
                // Expected when server closes
            }
        });
        serverThread.start();
    }

    @AfterEach
    void tearDown() throws IOException, InterruptedException {
        if (server != null) {
            server.close();
        }
        if (serverThread != null) {
            serverThread.join(2000);
        }
    }

    @Test
    void shouldVerifyRoundTripCommunicationWithHello() throws IOException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            assertFalse(client.isConnected());

            client.connect();
            assertTrue(client.isConnected());

            String response = client.sendAndReceive("HELLO");
            assertEquals("WORLD", response);
        }
    }

    @Test
    void shouldVerifyRoundTripWithLunabaseClientAlias() throws IOException {
        try (LunabaseClient client = new LunabaseClient("127.0.0.1", testPort)) {
            client.connect();
            assertTrue(client.isConnected());

            String response = client.sendAndReceive("hello");
            assertEquals("WORLD", response);
        }
    }

    @Test
    void shouldExecuteSetAndGetEndToEndOverTcp() throws IOException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            client.connect();

            String setResp = client.sendAndReceive("SET user:1 Alice");
            assertEquals("OK", setResp);

            String getResp = client.sendAndReceive("GET user:1");
            assertEquals("Alice", getResp);
        }
    }

    @Test
    void shouldExecuteExistsAndDelEndToEndOverTcp() throws IOException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            client.connect();

            assertEquals("0", client.sendAndReceive("EXISTS token"));

            client.sendAndReceive("SET token secret123");
            assertEquals("1", client.sendAndReceive("EXISTS token"));

            assertEquals("1", client.sendAndReceive("DEL token"));
            assertEquals("0", client.sendAndReceive("EXISTS token"));
            assertEquals("(nil)", client.sendAndReceive("GET token"));
        }
    }

    @Test
    void shouldHandleMultiWordValuesOverTcp() throws IOException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            client.connect();

            String setResp = client.sendAndReceive("SET bio Software Engineer at Elysium");
            assertEquals("OK", setResp);

            String getResp = client.sendAndReceive("GET bio");
            assertEquals("Software Engineer at Elysium", getResp);
        }
    }

    @Test
    void shouldHandleSyntaxAndUnknownCommandErrorsOverTcp() throws IOException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            client.connect();

            String unknownResp = client.sendAndReceive("UNKNOWN_CMD mykey");
            assertTrue(unknownResp.startsWith("ERR "));

            String missingArgResp = client.sendAndReceive("SET onlykey");
            assertTrue(missingArgResp.startsWith("ERR "));

            String missingKeyResp = client.sendAndReceive("GET");
            assertTrue(missingKeyResp.startsWith("ERR "));
        }
    }

    @Test
    void shouldRunCompleteDatabaseLifecycleOverTcp() throws IOException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            client.connect();

            // 1. SET
            assertEquals("OK", client.sendAndReceive("SET db Elysium"));

            // 2. GET
            assertEquals("Elysium", client.sendAndReceive("GET db"));

            // 3. EXISTS
            assertEquals("1", client.sendAndReceive("EXISTS db"));

            // 4. DEL
            assertEquals("1", client.sendAndReceive("DEL db"));

            // 5. GET after DEL
            assertEquals("(nil)", client.sendAndReceive("GET db"));
            assertEquals("0", client.sendAndReceive("EXISTS db"));
        }
    }

    @Test
    void shouldVerifyActualStorageStateDirectly() throws IOException {
        try (LunabaseClient client = new LunabaseClient("127.0.0.1", testPort)) {
            client.connect();

            client.sendAndReceive("SET key1 val1");
            client.sendAndReceive("SET key2 val2");

            assertEquals("val1", server.getExecutor().getDataStore().get("key1"));
            assertEquals("val2", server.getExecutor().getDataStore().get("key2"));
        }
    }

    @Test
    void shouldHandleQuitCommandGracefully() throws IOException, InterruptedException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            client.connect();
            String response = client.sendAndReceive("QUIT");
            assertEquals("OK", response);
            assertNull(client.receive());
        }
        serverThread.join(2000);
        assertFalse(serverThread.isAlive());
    }

    @Test
    void shouldIgnoreEmptyOrWhitespaceLines() throws IOException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            client.connect();
            client.send("");
            client.send("   ");
            client.send("SET test:key test:val");
            assertEquals("OK", client.receive());
            assertEquals("test:val", client.sendAndReceive("GET test:key"));
        }
    }

    @Test
    void shouldHandleAbruptClientDisconnectionGracefully() throws IOException, InterruptedException {
        try (ElysiumClient client = new ElysiumClient("127.0.0.1", testPort)) {
            client.connect();
            // Close abruptly without sending data
        }
        serverThread.join(2000);
        assertFalse(serverThread.isAlive());
    }

    @Test
    void shouldHandleTenSimultaneousClients() throws Exception {
        final int numberOfClients = 10;
        int multiClientPort = findFreePort();

        ElysiumServer multiClientServer = newIsolatedServer(multiClientPort, "multi-client");

        ExecutorService clientPool = Executors.newFixedThreadPool(numberOfClients);
        CountDownLatch connectedClients = new CountDownLatch(numberOfClients);
        CountDownLatch startCommunication = new CountDownLatch(1);
        Thread multiClientServerThread = null;

        try {
            multiClientServer.start();

            multiClientServerThread = new Thread(() -> {
                try {
                    multiClientServer.startAcceptingConnections();
                } catch (IOException e) {
                    if (!Thread.currentThread().isInterrupted()) {
                        throw new RuntimeException(e);
                    }
                }
            });
            multiClientServerThread.start();

            List<Future<String>> clientResults = new ArrayList<>();

            for (int i = 0; i < numberOfClients; i++) {
                Future<String> result = clientPool.submit(() -> {
                    try (ElysiumClient client =
                                 new ElysiumClient("127.0.0.1", multiClientPort)) {

                        client.connect();
                        connectedClients.countDown();

                        if (!startCommunication.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                    "Timed out waiting to start communication");
                        }

                        return client.sendAndReceive("HELLO");
                    }
                });
                clientResults.add(result);
            }

            assertTrue(
                    connectedClients.await(5, TimeUnit.SECONDS),
                    "All 10 clients should connect within 5 seconds");

            startCommunication.countDown();

            for (int i = 0; i < numberOfClients; i++) {
                assertEquals(
                        "WORLD",
                        clientResults.get(i).get(5, TimeUnit.SECONDS),
                        "Client " + i + " should receive WORLD");
            }

        } finally {
            startCommunication.countDown();
            clientPool.shutdownNow();
            multiClientServer.close();

            if (multiClientServerThread != null) {
                multiClientServerThread.join(2000);
            }
        }
    }

    @Test
    void shouldHandleConcurrentSetGetAndDelOperations() throws Exception {
        final int numberOfClients = 10;
        int port = findFreePort();

        ElysiumServer concurrentServer = newIsolatedServer(port, "concurrent");
        ExecutorService pool = Executors.newFixedThreadPool(numberOfClients);
        Thread serverThread = null;

        try {
            concurrentServer.start();

            serverThread = new Thread(() -> {
                try {
                    concurrentServer.startAcceptingConnections();
                } catch (IOException e) {
                    if (!Thread.currentThread().isInterrupted()) {
                        throw new RuntimeException(e);
                    }
                }
            });
            serverThread.start();

            List<Future<String>> results = new ArrayList<>();

            // Phase 1: Concurrent SET operations
            for (int i = 0; i < numberOfClients; i++) {
                final int id = i;
                results.add(pool.submit(() -> {
                    try (ElysiumClient client =
                                 new ElysiumClient("127.0.0.1", port)) {
                        client.connect();
                        return client.sendAndReceive("SET key" + id + " value" + id);
                    }
                }));
            }

            for (Future<String> result : results) {
                assertEquals("OK", result.get(5, TimeUnit.SECONDS));
            }

            // Phase 2: Concurrent GET operations
            results.clear();
            for (int i = 0; i < numberOfClients; i++) {
                final int id = i;
                results.add(pool.submit(() -> {
                    try (ElysiumClient client =
                                 new ElysiumClient("127.0.0.1", port)) {
                        client.connect();
                        return client.sendAndReceive("GET key" + id);
                    }
                }));
            }

            for (int i = 0; i < numberOfClients; i++) {
                assertEquals("value" + i,
                        results.get(i).get(5, TimeUnit.SECONDS));
            }

            // Phase 3: Concurrent DEL operations
            results.clear();
            for (int i = 0; i < numberOfClients; i++) {
                final int id = i;
                results.add(pool.submit(() -> {
                    try (ElysiumClient client =
                                 new ElysiumClient("127.0.0.1", port)) {
                        client.connect();
                        return client.sendAndReceive("DEL key" + id);
                    }
                }));
            }

            for (Future<String> result : results) {
                assertEquals("1", result.get(5, TimeUnit.SECONDS));
            }

        } finally {
            pool.shutdownNow();
            concurrentServer.close();

            if (serverThread != null) {
                serverThread.join(2000);
            }
        }
    }

    private int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private void waitForActiveConnections(
            MemoryMetrics metrics, long expected) throws InterruptedException {

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);

        while (System.nanoTime() < deadline) {
            if (metrics.getActiveConnections() == expected) {
                return;
            }
            Thread.sleep(10);
        }

        assertEquals(expected, metrics.getActiveConnections());
    }

    @Test
    void shouldTrackSingleActiveConnection() throws Exception {
        MemoryMetrics metrics = server.getExecutor().getMetrics();

        try (Socket client = new Socket("127.0.0.1", testPort)) {
            waitForActiveConnections(metrics, 1);
        }

        waitForActiveConnections(metrics, 0);
    }

    @Test
    void shouldTrackMultipleActiveConnections() throws Exception {
        int port = findFreePort();
        ElysiumServer multiServer = newIsolatedServer(port, "track-multi");

        Thread acceptingThread = null;
        List<Socket> clients = new ArrayList<>();

        try {
            multiServer.start();

            acceptingThread = new Thread(() -> {
                try {
                    multiServer.startAcceptingConnections();
                } catch (IOException e) {
                    if (!Thread.currentThread().isInterrupted()) {
                        throw new RuntimeException(e);
                    }
                }
            });
            acceptingThread.start();

            MemoryMetrics metrics = multiServer.getExecutor().getMetrics();

            for (int i = 0; i < 5; i++) {
                clients.add(new Socket("127.0.0.1", port));
            }

            waitForActiveConnections(metrics, 5);
            assertEquals(5, metrics.getActiveConnections());

        } finally {
            for (Socket client : clients) {
                client.close();
            }

            waitForActiveConnections(
                    multiServer.getExecutor().getMetrics(), 0);

            multiServer.close();

            if (acceptingThread != null) {
                acceptingThread.join(2000);
            }
        }
    }

    @Test
    void shouldStartMonitoringApiAlongsideTcpServer() throws Exception {
        int monitoringPort = server.getMonitoringPort();

        URI uri = URI.create(
                "http://localhost:" + monitoringPort + "/monitor/info");

        HttpURLConnection connection =
                (HttpURLConnection) uri.toURL().openConnection();

        connection.setRequestMethod("GET");

        try {
            assertEquals(200, connection.getResponseCode());

            String response = new String(
                    connection.getInputStream().readAllBytes());

            assertTrue(response.contains("\"keys\": 0"));
            assertTrue(response.contains("\"active_connections\": 0"));
        } finally {
            connection.disconnect();
        }
    }

    @Test
    void shouldStopMonitoringApiWhenElysiumServerCloses() throws Exception {
        int monitoringPort = server.getMonitoringPort();

        server.close();

        URI uri = URI.create(
                "http://localhost:" + monitoringPort + "/monitor/info");

        assertThrows(
                IOException.class,
                () -> {
                    HttpURLConnection connection =
                            (HttpURLConnection) uri.toURL().openConnection();

                    connection.setConnectTimeout(1000);
                    connection.setReadTimeout(1000);
                    connection.getResponseCode();
                });
    }
}