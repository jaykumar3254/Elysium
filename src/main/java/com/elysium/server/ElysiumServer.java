
package com.elysium.server;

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
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.elysium.command.CommandExecutor;
import com.elysium.monitor.MonitoringServer;
import com.elysium.storage.MemoryStore;
import com.elysium.storage.ExpirationWorker;

import java.nio.file.Files;
import java.nio.file.Path;

import com.elysium.persistence.SnapshotData;
import com.elysium.persistence.SnapshotManager;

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
                        "data/elysium.snapshot")));
    }

    public ElysiumServer(
            int port,
            int monitoringPort,
            CommandExecutor executor,
            Path snapshotPath) {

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

    public synchronized void saveSnapshot() throws IOException {

        if (!(executor.getDataStore() instanceof MemoryStore memoryStore)) {
            throw new IOException(
                    "Snapshot saving requires a MemoryStore");
        }

        SnapshotData snapshot = memoryStore.createSnapshot();

        SnapshotManager.save(snapshot, snapshotPath);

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

    private void handleClient(Socket clientSocket) throws IOException {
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
                } else {
                    writer.println(executor.execute(line));
                }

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
}
