
package com.elysium.server;

import java.io.IOException;
import java.net.ServerSocket;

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
            System.out.println(
                    "Press Ctrl+C to stop the server process.");
            Thread.currentThread().join();
        } catch (IOException e) {
            System.err.println(
                    "Failed to start or run server: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
