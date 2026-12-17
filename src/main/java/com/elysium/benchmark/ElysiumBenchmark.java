package com.elysium.benchmark;

import com.elysium.client.ElysiumClient;

import java.io.IOException;
import java.util.Arrays;

/**
 * Simple TCP benchmark runner for measuring ElysiumServer throughput
 * (ops/sec) and latency percentiles (avg, p50, p95, p99).
 */
public class ElysiumBenchmark {

    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 6379;
    private static final int DEFAULT_OPERATIONS = 5000;

    private final String host;
    private final int port;
    private final int operations;

    public ElysiumBenchmark(String host, int port, int operations) {
        this.host = host;
        this.port = port;
        this.operations = operations;
    }

    public void run() throws IOException {
        System.out.printf("Running Elysium benchmark against %s:%d (%d ops per workload)...%n%n",
                host, port, operations);

        try (ElysiumClient client = new ElysiumClient(host, port)) {
            client.connect();

            // Warm-up (not measured)
            for (int i = 0; i < Math.min(200, operations); i++) {
                client.sendAndReceive("SET warmup:" + i + " val");
                client.sendAndReceive("GET warmup:" + i);
                client.sendAndReceive("DEL warmup:" + i);
            }

            runWorkload("SET", client, i -> "SET bench:" + i + " value:" + i);
            runWorkload("GET", client, i -> "GET bench:" + i);
            runWorkload("DEL", client, i -> "DEL bench:" + i);
        }

        System.out.println("\nBenchmark complete.");
    }

    private void runWorkload(String name, ElysiumClient client, CommandFactory factory) throws IOException {
        long[] latenciesNanos = new long[operations];
        long totalStart = System.nanoTime();

        for (int i = 0; i < operations; i++) {
            String cmd = factory.create(i);
            long opStart = System.nanoTime();
            String response = client.sendAndReceive(cmd);
            long opEnd = System.nanoTime();

            if (response == null) {
                throw new IOException("Server closed connection during " + name + " benchmark at op " + i);
            }

            latenciesNanos[i] = opEnd - opStart;
        }

        long totalElapsedNanos = System.nanoTime() - totalStart;
        double totalSeconds = totalElapsedNanos / 1_000_000_000.0;
        double opsPerSec = operations / totalSeconds;

        Arrays.sort(latenciesNanos);
        double avgMs = Arrays.stream(latenciesNanos).average().orElse(0.0) / 1_000_000.0;
        double p50Ms = percentile(latenciesNanos, 50) / 1_000_000.0;
        double p95Ms = percentile(latenciesNanos, 95) / 1_000_000.0;
        double p99Ms = percentile(latenciesNanos, 99) / 1_000_000.0;

        System.out.printf(
                "%-4s | %,10.1f ops/sec | avg: %6.3f ms | p50: %6.3f ms | p95: %6.3f ms | p99: %6.3f ms%n",
                name, opsPerSec, avgMs, p50Ms, p95Ms, p99Ms
        );
    }

    private long percentile(long[] sortedValues, int percentile) {
        if (sortedValues.length == 0) {
            return 0;
        }
        int index = (int) Math.ceil((percentile / 100.0) * sortedValues.length) - 1;
        index = Math.max(0, Math.min(index, sortedValues.length - 1));
        return sortedValues[index];
    }

    @FunctionalInterface
    private interface CommandFactory {
        String create(int index);
    }

    public static void main(String[] args) throws IOException {
        String host = args.length >= 1 ? args[0] : DEFAULT_HOST;
        int port = args.length >= 2 ? Integer.parseInt(args[1]) : DEFAULT_PORT;
        int operations = args.length >= 3 ? Integer.parseInt(args[2]) : DEFAULT_OPERATIONS;

        new ElysiumBenchmark(host, port, operations).run();
    }
}