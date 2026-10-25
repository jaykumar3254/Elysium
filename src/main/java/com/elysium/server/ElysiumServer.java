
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

import com.elysium.command.CommandExecutor;
import com.elysium.storage.MemoryStore;

public class ElysiumServer implements AutoCloseable {

    private final int port;
    private final CommandExecutor executor;
    private ServerSocket serverSocket;
    
    public ElysiumServer(int port) {
        this(port, new CommandExecutor(new MemoryStore()));
    }

    public ElysiumServer(int port, CommandExecutor executor) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException(
                    "Port must be between 1 and 65535");
        }

        this.port = port;
        this.executor = Objects.requireNonNull(executor, "CommandExecutor cannot be null");
    }

    public void start() throws IOException {
        if (serverSocket != null && !serverSocket.isClosed()) {
            throw new IllegalStateException("Server is already running");
        }

        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress(port));
        System.out.println(
                "ElysiumServer started on port "
                        + serverSocket.getLocalPort());
    }

    public void acceptOneConnection() throws IOException {
        if (serverSocket == null || serverSocket.isClosed()) {
            throw new IllegalStateException(
                    "Start the server before accepting connections");
        }

        System.out.println("Waiting for a client connection...");

        try (Socket clientSocket = serverSocket.accept()) {
            System.out.println(
                    "Client connected from "
                            + clientSocket.getRemoteSocketAddress());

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

                    if ("QUIT".equalsIgnoreCase(trimmed) || "EXIT".equalsIgnoreCase(trimmed)) {
                        writer.println("OK");
                        break;
                    }

                    if ("HELLO".equalsIgnoreCase(trimmed)) {
                        writer.println("WORLD");
                    } else {
                        writer.println(executor.execute(line));
                    }
                }
            } catch (SocketException e) {
                System.out.println("Client disconnected: " + e.getMessage());
            }
        }

        System.out.println("Client connection closed.");
    }

    public CommandExecutor getExecutor() {
        return executor;
    }

    @Override
    public void close() throws IOException {
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
            System.out.println("ElysiumServer stopped.");
        }
    }

    public static void main(String[] args) {
        int port = 6379;

        try (ElysiumServer server = new ElysiumServer(port)) {
            server.start();
            server.acceptOneConnection();
        } catch (IOException e) {
            System.err.println(
                    "Server error: " + e.getMessage());
        }
    }
}