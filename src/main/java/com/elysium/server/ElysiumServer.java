
package com.elysium.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ElysiumServer implements AutoCloseable {

    private final int port;
    private ServerSocket serverSocket;
    
    public ElysiumServer(int port) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException(
                    "Port must be between 1 and 65535");
        }

        this.port = port;
    }

    public void start() throws IOException {
        if (serverSocket != null && !serverSocket.isClosed()) {
            throw new IllegalStateException("Server is already running");
        }

        serverSocket = new ServerSocket(port);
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

        try (Socket clientSocket = serverSocket.accept();
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(
                             clientSocket.getInputStream(),
                             StandardCharsets.UTF_8));
             PrintWriter writer = new PrintWriter(
                     new OutputStreamWriter(
                             clientSocket.getOutputStream(),
                             StandardCharsets.UTF_8),
                     true)) {

            System.out.println(
                    "Client connected from "
                            + clientSocket.getRemoteSocketAddress());

            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println("Received: " + line);

                if ("HELLO".equalsIgnoreCase(line.trim())) {
                    writer.println("WORLD");
                }
            }
        }

        System.out.println("Client connection closed.");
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