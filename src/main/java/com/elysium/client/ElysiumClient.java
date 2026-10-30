package com.elysium.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ElysiumClient implements AutoCloseable {

    private final String host;
    private final int port;
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;

    public ElysiumClient() {
        this("127.0.0.1", 6379);
    }

    public ElysiumClient(String host, int port) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Host cannot be null or blank");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535");
        }

        this.host = host;
        this.port = port;
    }

    public void connect() throws IOException {
        if (socket != null && !socket.isClosed()) {
            throw new IllegalStateException("Client is already connected");
        }

        socket = new Socket(host, port);
        reader = new BufferedReader(
                new InputStreamReader(
                        socket.getInputStream(),
                        StandardCharsets.UTF_8));
        writer = new PrintWriter(
                new OutputStreamWriter(
                        socket.getOutputStream(),
                        StandardCharsets.UTF_8),
                true);
    }

    public void send(String message) throws IOException {
        ensureConnected();
        writer.println(message);
    }

    public String receive() throws IOException {
        ensureConnected();
        return reader.readLine();
    }

    public String sendAndReceive(String message) throws IOException {
        send(message);
        return receive();
    }

    public boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    private void ensureConnected() {
        if (!isConnected()) {
            throw new IllegalStateException("Client is not connected. Call connect() first.");
        }
    }

    @Override
    public void close() throws IOException {
        if (writer != null) {
            writer.close();
        }
        if (reader != null) {
            reader.close();
        }
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }

    public void runMvpFlow() throws IOException {
        System.out.println("--- Starting Elysium MVP Flow ---");

        // 1. SET
        System.out.println("> SET framework Elysium");
        String setResponse = sendAndReceive("SET framework Elysium");
        System.out.println("< " + setResponse);

        // 2. GET
        System.out.println("> GET framework");
        String getResponse = sendAndReceive("GET framework");
        System.out.println("< " + getResponse);

        // 3. EXISTS
        System.out.println("> EXISTS framework");
        String existsResponse = sendAndReceive("EXISTS framework");
        System.out.println("< " + existsResponse);

        // 4. DEL
        System.out.println("> DEL framework");
        String delResponse = sendAndReceive("DEL framework");
        System.out.println("< " + delResponse);

        // 5. GET after DEL
        System.out.println("> GET framework");
        String getAfterDelResponse = sendAndReceive("GET framework");
        System.out.println("< " + getAfterDelResponse);

        System.out.println("--- MVP Flow Completed Successfully ---");
    }

    public static void main(String[] args) {
        try (ElysiumClient client = new ElysiumClient()) {
            System.out.println("Connecting to ElysiumServer at 127.0.0.1:6379...");
            client.connect();
            client.runMvpFlow();
        } catch (IOException e) {
            System.err.println("Client communication error: " + e.getMessage());
        }
    }
}
