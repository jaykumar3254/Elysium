package com.elysium.server;

import com.elysium.command.CommandExecutor;
import com.elysium.monitor.MonitoringServer;
import com.elysium.persistence.SnapshotData;
import com.elysium.persistence.SnapshotManager;
import com.elysium.persistence.WALManager;
import com.elysium.persistence.WalReadResult;
import com.elysium.storage.ExpirationWorker;
import com.elysium.storage.MemoryStore;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ElysiumServer implements AutoCloseable {

    private final int port;
    private final CommandExecutor executor;
    private final ExecutorService clientPool;

    private ServerSocket serverSocket;
    private ExpirationWorker expirationWorker;
    private boolean closed;

    private final int monitoringPort;
    private MonitoringServer monitoringServer;

    private final Path snapshotPath;
    private final Path walPath;
    private WALManager walManager;

    public ElysiumServer(int port) {
        this(port, 8080, new CommandExecutor(new MemoryStore()));
    }

    public ElysiumServer(int port, CommandExecutor executor) {
        this(port, 8080, executor);
    }

    public ElysiumServer(int port, int monitoringPort) {
        this(port, monitoringPort, new CommandExecutor(new MemoryStore()));
    }

    public ElysiumServer(
            int port,
            int monitoringPort,
            CommandExecutor executor) {

        this(
                port,
                monitoringPort,
                executor,
                Path.of(System.getProperty(
                        "elysium.snapshot-file",
                        "data/elysium.snapshot")),
                Path.of(System.getProperty(
                        "elysium.wal-file",
                        "data/elysium.wal")));
    }

    public ElysiumServer(
            int port,
            int monitoringPort,
            CommandExecutor executor,
            Path snapshotPath) {

        this(
                port,
                monitoringPort,
                executor,
                snapshotPath,
                snapshotPath.resolveSibling("elysium.wal"));
    }

    public ElysiumServer(
            int port,
            int monitoringPort,
            CommandExecutor executor,
            Path snapshotPath,
            Path walPath) {

        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException(
                    "TCP port must be between 1 and 65535");
        }

        if (monitoringPort < 0 || monitoringPort > 65535) {
            throw new IllegalArgumentException(
                    "Monitoring port must be between 0 and 65535");
        }

        this.port = port;
        this.monitoringPort = monitoringPort;

        this.executor = Objects.requireNonNull(
                executor, "CommandExecutor cannot be null");

        this.snapshotPath = Objects.requireNonNull(
                snapshotPath, "Snapshot path cannot be null");

        this.walPath = Objects.requireNonNull(
                walPath, "WAL path cannot be null");

        this.clientPool = Executors.newFixedThreadPool(10);
    }

    private void restoreSnapshotIfPresent() throws IOException {

        if (Files.notExists(snapshotPath)) {
            System.out.println(
                    "No snapshot found. Starting with an empty store.");
            return;
        }

        if (!Files.exists(snapshotPath)) {
            throw new IOException(
                    "Cannot determine whether snapshot exists: "
                            + snapshotPath);
        }

        if (!(executor.getDataStore() instanceof MemoryStore memoryStore)) {
            throw new IOException(
                    "Snapshot restoration requires a MemoryStore");
        }

        try {
            SnapshotData snapshot = SnapshotManager.load(snapshotPath);

            memoryStore.restoreSnapshot(snapshot);

            System.out.println(
                    "Snapshot restored successfully from: "
                            + snapshotPath);

        } catch (IOException | RuntimeException e) {
            throw new IOException(
                    "Failed to restore Elysium snapshot from: "
                            + snapshotPath,
                    e);
        }
    }

    private void replayWalIfPresent() throws IOException {

        if (Files.notExists(walPath)) {
            return;
        }

        if (!(executor.getDataStore() instanceof MemoryStore memoryStore)) {
            throw new IOException(
                    "WAL replay requires a MemoryStore");
        }

        WALManager replayManager = new WALManager(walPath);
        WalReadResult result = replayManager.readAll();

        int count = memoryStore.replayWal(result);

        if (result.hasIncompleteTail()) {
            System.out.println(
                    "WAL replay stopped at incomplete trailing record at byte offset: "
                            + result.getIncompleteTailOffset().getAsLong());
        }

        System.out.println(
                "WAL replayed successfully (" + count + " record(s)) from: "
                        + walPath);
    }

    public synchronized void saveSnapshot() throws IOException {

        if (!(executor.getDataStore() instanceof MemoryStore memoryStore)) {
            throw new IOException(
                    "Snapshot saving requires a MemoryStore");
        }

        SnapshotData snapshot = memoryStore.createSnapshot();

        SnapshotManager.save(snapshot, snapshotPath);

        if (walManager != null) {
            walManager.reset();
        }

        System.out.println(
                "Snapshot saved successfully to: " + snapshotPath);
    }

    public synchronized void start() throws IOException {
        if (closed) {
            throw new IllegalStateException(
                    "Server cannot be restarted after shutdown");
        }

        if (serverSocket != null && !serverSocket.isClosed()) {
            throw new IllegalStateException("Server is already started");
        }

        restoreSnapshotIfPresent();
        replayWalIfPresent();

        if (executor.getDataStore() instanceof MemoryStore memoryStore) {
            walManager = new WALManager(walPath);
            walManager.open();
            memoryStore.setWalManager(walManager);
        }

        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress(port));

        try {
            monitoringServer =
                    new MonitoringServer(monitoringPort, executor);

            monitoringServer.start();

            if (executor.getDataStore() instanceof MemoryStore memoryStore) {
                expirationWorker = new ExpirationWorker(memoryStore, 1000);
                expirationWorker.start();
            }

        } catch (IOException | RuntimeException e) {
            if (monitoringServer != null) {
                monitoringServer.close();
                monitoringServer = null;
            }

            if (walManager != null) {
                walManager.close();
                walManager = null;
            }

            serverSocket.close();
            serverSocket = null;

            throw e;
        }

        System.out.println(
                "ElysiumServer started on port "
                        + serverSocket.getLocalPort());

        System.out.println(
                "Monitoring API available on port "
                        + monitoringServer.getPort());
    }

    // Existing single-client method retained for backward compatibility.
    public void acceptOneConnection() throws IOException {
        ensureServerStarted();

        try (Socket clientSocket = serverSocket.accept()) {
            handleTrackedClient(clientSocket);
        }
    }

    // Accepts clients continuously and delegates them to worker threads.
    public void startAcceptingConnections() throws IOException {
        ensureServerStarted();

        System.out.println("ElysiumServer is accepting multiple clients...");

        try {
            while (!serverSocket.isClosed()) {
                Socket clientSocket = serverSocket.accept();

                System.out.println(
                        "Client connected: "
                                + clientSocket.getRemoteSocketAddress());

                clientPool.submit(() -> {
                    try (clientSocket) {
                        handleTrackedClient(clientSocket);
                    } catch (IOException e) {
                        System.err.println(
                                "Client handling error: " + e.getMessage());
                    }
                });
            }
        } catch (SocketException e) {
            if (!serverSocket.isClosed()) {
                throw e;
            }
        }
    }

    private static final int MAX_COMMAND_LENGTH = 64 * 1024; // 64 KB limit

    private void handleClient(Socket clientSocket) throws IOException {
        String requiredPassword = System.getenv("ELYSIUM_PASSWORD");
        boolean authRequired = requiredPassword != null && !requiredPassword.isBlank();
        boolean authenticated = !authRequired;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        clientSocket.getInputStream(),
                        StandardCharsets.UTF_8));
             PrintWriter writer = new PrintWriter(
                     new OutputStreamWriter(
                             clientSocket.getOutputStream(),
                             StandardCharsets.UTF_8),
                     true)) {

            String line;

            while ((line = reader.readLine()) != null) {
                if (line.length() > MAX_COMMAND_LENGTH) {
                    writer.println("ERR command exceeds maximum allowed length");
                    continue;
                }

                String trimmed = line.trim();

                if (trimmed.isEmpty()) {
                    continue;
                }

                System.out.println("Received: " + line);

                if ("QUIT".equalsIgnoreCase(trimmed)
                        || "EXIT".equalsIgnoreCase(trimmed)) {
                    writer.println("OK");
                    break;
                }

                if ("HELLO".equalsIgnoreCase(trimmed)) {
                    writer.println("WORLD");
                    continue;
                }

                if (trimmed.regionMatches(true, 0, "AUTH ", 0, 5)
                        || "AUTH".equalsIgnoreCase(trimmed)) {
                    if (!authRequired) {
                        writer.println("OK");
                        continue;
                    }
                    String provided = trimmed.length() > 5 ? trimmed.substring(5).trim() : "";
                    if (requiredPassword.equals(provided)) {
                        authenticated = true;
                        writer.println("OK");
                    } else {
                        authenticated = false;
                        writer.println("ERR invalid password");
                    }
                    continue;
                }

                if (!authenticated) {
                    writer.println("ERR NOAUTH Authentication required");
                    continue;
                }

                writer.println(executor.execute(line));

                if (writer.checkError()) {
                    break;
                }
            }
        } catch (SocketException e) {
            System.out.println(
                    "Client disconnected: " + e.getMessage());
        }

        System.out.println("Client connection closed.");
    }

    private void ensureServerStarted() {
        if (serverSocket == null || serverSocket.isClosed()) {
            throw new IllegalStateException(
                    "Start the server before accepting connections");
        }
    }

    public CommandExecutor getExecutor() {
        return executor;
    }

    @Override
    public synchronized void close() throws IOException {
        if (closed) {
            return;
        }

        closed = true;

        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }

        if (expirationWorker != null) {
            expirationWorker.close();
        }

        if (monitoringServer != null) {
            monitoringServer.close();
            monitoringServer = null;
        }

        if (executor.getDataStore() instanceof MemoryStore memoryStore) {
            memoryStore.setWalManager(null);
        }

        if (walManager != null) {
            walManager.close();
            walManager = null;
        }

        clientPool.shutdownNow();

        System.out.println("ElysiumServer stopped.");
    }

    public static void main(String[] args) {
        int port = 6379;

        try (ElysiumServer server = new ElysiumServer(port)) {
            server.start();
            server.startAcceptingConnections();
        } catch (IOException e) {
            System.err.println(
                    "Server error: " + e.getMessage());
        }
    }

    private void handleTrackedClient(Socket clientSocket) throws IOException {
        executor.getMetrics().incrementActiveConnections();

        try {
            handleClient(clientSocket);
        } finally {
            executor.getMetrics().decrementActiveConnections();
        }
    }

    public int getMonitoringPort() {
        if (monitoringServer == null) {
            throw new IllegalStateException(
                    "Monitoring server has not been started");
        }

        return monitoringServer.getPort();
    }

    public Path getWalPath() {
        return walPath;
    }
}