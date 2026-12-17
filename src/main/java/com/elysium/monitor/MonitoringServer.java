
package com.elysium.monitor;

import com.elysium.command.CommandExecutor;
import com.elysium.metrics.MemoryMetrics;
import com.elysium.storage.MemoryStore;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Objects;


public final class MonitoringServer implements AutoCloseable {

    private static final String MONITOR_PATH = "/monitor/info";
    private final HttpServer httpServer;
    private final CommandExecutor executor;

    public MonitoringServer(int port, CommandExecutor executor)
            throws IOException {

        this.executor = Objects.requireNonNull(
        executor, "CommandExecutor cannot be null");

        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException(
                    "Port must be between 0 and 65535");
        }

        httpServer = HttpServer.create(
                new InetSocketAddress(port), 0);

        httpServer.createContext(MONITOR_PATH, exchange ->
                handleMonitorRequest(exchange));

        httpServer.createContext("/monitor/keys", exchange -> {
            exchange.getResponseHeaders().set(
                    "Access-Control-Allow-Origin",
                    "https://thorough-mindfulness-production-1d460653.up.railway.app");

            exchange.getResponseHeaders().set(
                    "Access-Control-Allow-Methods",
                    "GET, OPTIONS");

            exchange.getResponseHeaders().set(
                    "Access-Control-Allow-Headers",
                    "Content-Type");

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
                return;
            }

            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET, OPTIONS");
                sendResponse(exchange, 405, "Method Not Allowed");
                return;
            }

            String response = buildKeysResponse();
            sendResponse(exchange, 200, response);
        });
        }

    private void handleMonitorRequest(HttpExchange exchange)
            throws IOException {

        // Allow requests from the React dashboard
        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Origin",
                "https://thorough-mindfulness-production-1d460653.up.railway.app");

        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Methods",
                "GET, OPTIONS");

        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Headers",
                "Content-Type");

        // Handle browser preflight requests
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Allow", "GET");
            sendResponse(exchange, 405, "Method Not Allowed");
            return;
        }

        String response = buildMonitoringResponse();
        sendResponse(exchange, 200, response);
    }
    private void sendResponse(
            HttpExchange exchange,
            int statusCode,
            String response) throws IOException {

        byte[] responseBytes =
                response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
            "Cache-Control", "no-store");

        exchange.getResponseHeaders().set(
            "Content-Type",
            "application/json; charset=UTF-8");

        exchange.sendResponseHeaders(statusCode, responseBytes.length);

        try (var outputStream = exchange.getResponseBody()) {
            outputStream.write(responseBytes);
        }
    }

    public void start() {
        httpServer.start();
        System.out.println(
                "Monitoring API started on port "
                        + httpServer.getAddress().getPort());
    }

    public int getPort() {
        return httpServer.getAddress().getPort();
    }

    @Override
    public void close() {
        httpServer.stop(0);
    }
    private String buildMonitoringResponse() {

        String memoryStatus = "unavailable";

        MemoryMetrics metrics = executor.getMetrics();
        long totalKeys = 0;
        long usedMemoryBytes = 0;
        long maxMemoryBytes = 0;
        long evictedKeys = 0;

        if (executor.getDataStore() instanceof MemoryStore memoryStore) {
            totalKeys = memoryStore.getTotalKeyCount();
            
            usedMemoryBytes =
                    memoryStore.getEstimatedMemoryUsageBytes();

            maxMemoryBytes = memoryStore.getMaxMemoryBytes();

            evictedKeys = memoryStore.getEvictedKeyCount();
        }

        double memoryUsagePercent = maxMemoryBytes > 0
            ? (usedMemoryBytes * 100.0) / maxMemoryBytes
            : 0.0;

        if (executor.getDataStore() instanceof MemoryStore memoryStore) {
            memoryStatus = memoryStore.getMemoryStatus(memoryUsagePercent);
        }

        return String.format(
                java.util.Locale.ROOT,
                """
                {
                "keys": %d,
                "evicted_keys": %d,
                "used_memory_bytes": %d,
                "max_memory_bytes": %d,
                "memory_usage_percent": %.2f,
                "memory_status": "%s",
                "active_connections": %d,
                "commands": {
                    "get": %d,
                    "set": %d,
                    "del": %d,
                    "incr": %d,
                    "decr": %d,
                    "expire": %d
                }
                }
                """,
                totalKeys,
                evictedKeys,
                usedMemoryBytes,
                maxMemoryBytes,
                memoryUsagePercent,
                memoryStatus,
                metrics.getActiveConnections(),
                metrics.getGetCount(),
                metrics.getSetCount(),
                metrics.getDelCount(),
                metrics.getIncrCount(),
                metrics.getDecrCount(),
                metrics.getExpireCount()
        );
    }
private String buildKeysResponse() {

    if (!(executor.getDataStore() instanceof MemoryStore memoryStore)) {
        return "{\"keys\": []}";
    }

    try {
        var keys = memoryStore.getKeySnapshot();

        var objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

        return objectMapper.writeValueAsString(
                java.util.Map.of("keys", keys)
        );

    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
        throw new IllegalStateException(
                "Failed to serialize monitoring keys", e
        );
    }
}
}
