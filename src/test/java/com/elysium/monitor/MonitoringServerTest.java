
package com.elysium.monitor;

import com.elysium.command.CommandExecutor;
import com.elysium.config.MemoryConfig;
import com.elysium.storage.MemoryStore;

import org.junit.jupiter.api.Test;

import java.net.HttpURLConnection;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

class MonitoringServerTest {

    @Test
    void shouldStartMonitoringServer() throws Exception {
        CommandExecutor executor =
                new CommandExecutor(new MemoryStore());

        try (MonitoringServer server =
                     new MonitoringServer(0, executor)) {

            server.start();

            assertTrue(server.getPort() > 0);
        }
    }

    @Test
    void shouldReturnOkForGetRequest() throws Exception {
        CommandExecutor executor =
                new CommandExecutor(new MemoryStore());

        try (MonitoringServer server =
                     new MonitoringServer(0, executor)) {

            server.start();

            URI uri = URI.create(
                    "http://localhost:" + server.getPort()
                            + "/monitor/info");

            HttpURLConnection connection =
                    (HttpURLConnection) uri.toURL().openConnection();

            connection.setRequestMethod("GET");

            assertEquals(200, connection.getResponseCode());

            String response = new String(
                    connection.getInputStream().readAllBytes());

            assertTrue(response.contains("\"keys\": 0"));
            assertTrue(response.contains("\"used_memory_bytes\": 0"));
            assertTrue(response.contains("\"active_connections\": 0"));
            assertTrue(response.contains("\"memory_status\": \"normal\""));

            assertTrue(connection.getContentType()
                    .contains("application/json"));
                    assertTrue(response.contains("\"evicted_keys\": 0"));

            connection.disconnect();
        }
    }

    @Test
    void shouldRejectUnsupportedHttpMethod() throws Exception {
        CommandExecutor executor =
                new CommandExecutor(new MemoryStore());

        try (MonitoringServer server =
                     new MonitoringServer(0, executor)) {

            server.start();

            URI uri = URI.create(
                    "http://localhost:" + server.getPort()
                            + "/monitor/info");

            HttpURLConnection connection =
                    (HttpURLConnection) uri.toURL().openConnection();

            connection.setRequestMethod("POST");

            assertEquals(405, connection.getResponseCode());
            assertEquals(
                    "GET",
                    connection.getHeaderField("Allow"));

            connection.disconnect();
        }
    }

    @Test
    void shouldRejectInvalidPort() {
        CommandExecutor executor =
                new CommandExecutor(new MemoryStore());

        assertThrows(
                IllegalArgumentException.class,
                () -> new MonitoringServer(-1, executor));
    }

    @Test
    void shouldRejectNullExecutor() {
        assertThrows(
                NullPointerException.class,
                () -> new MonitoringServer(0, null));
    }

@Test
void shouldReturnJsonMonitoringInformation() throws Exception {
    MemoryStore store = new MemoryStore();
    CommandExecutor executor = new CommandExecutor(store);

    executor.execute("SET name Alfred");
    executor.execute("GET name");
    executor.execute("INCR counter");

    try (MonitoringServer server =
                 new MonitoringServer(0, executor)) {

        server.start();

        URI uri = URI.create(
                "http://localhost:" + server.getPort()
                        + "/monitor/info");

        HttpURLConnection connection =
                (HttpURLConnection) uri.toURL().openConnection();

        connection.setRequestMethod("GET");

        assertEquals(200, connection.getResponseCode());

        String response = new String(
                connection.getInputStream().readAllBytes());

        assertTrue(response.contains("\"keys\": 2"));
        assertTrue(response.contains("\"get\": 1"));
        assertTrue(response.contains("\"set\": 1"));
        assertTrue(response.contains("\"incr\": 1"));
        assertTrue(response.contains("\"active_connections\": 0"));
        assertTrue(response.contains("\"used_memory_bytes\":"));

        assertTrue(connection.getContentType()
                .contains("application/json"));

        connection.disconnect();
    }
}

@Test
void shouldExposeEvictedKeyCountInMonitoringResponse() throws Exception {
    MemoryStore store = new MemoryStore(new MemoryConfig(8));

    store.set("A", "one");
    store.set("B", "two");

    // Refresh A, making B the least recently used key.
    store.get("A");

    // This insertion requires eviction of B.
    store.set("C", "new");

    assertEquals(1L, store.getEvictedKeyCount());

    CommandExecutor executor = new CommandExecutor(store);

    try (MonitoringServer server =
                 new MonitoringServer(0, executor)) {

        server.start();

        URI uri = URI.create(
                "http://localhost:" + server.getPort()
                        + "/monitor/info");

        HttpURLConnection connection =
                (HttpURLConnection) uri.toURL().openConnection();

        connection.setRequestMethod("GET");

        assertEquals(200, connection.getResponseCode());

        String response = new String(
                connection.getInputStream().readAllBytes());

        assertTrue(response.contains("\"evicted_keys\": 1"));

        connection.disconnect();
    }
}

}
