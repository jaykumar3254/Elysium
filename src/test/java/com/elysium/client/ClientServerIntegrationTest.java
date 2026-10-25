package com.elysium.client;

import java.io.IOException;
import java.net.ServerSocket;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.elysium.server.ElysiumServer;

class ClientServerIntegrationTest {

    private ElysiumServer server;
    private Thread serverThread;
    private int testPort;

    @BeforeEach
    void setUp() throws IOException {
        testPort = findFreePort();
        server = new ElysiumServer(testPort);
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

    private int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
