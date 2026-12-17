package com.elysium.benchmark;

import com.elysium.client.ElysiumClient;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Multi-client TCP benchmark runner for measuring ElysiumServer throughput
 * and latency under concurrent load.
 */
public class ElysiumConcurrentBenchmark {

    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 6379;
    private static final int DEFAULT_CLIENTS = 10;
    private static final int DEFAULT_OPS_PER_CLIENT = 500;

    private final String host;
    private final int port;
    private final int clients;
    private final int opsPerClient;

    public ElysiumConcurrentBenchmark(String host, int port, int clients, int opsPerClient) {
        this.host = host;
        this.port = port;
        this.clients = clients;
        this.opsPerClient = opsPerClient;
    }

    public void run() throws Exception {
        int totalOps = clients * opsPerClient;
        System.out.printf(
                "Running concurrent benchmark: %d clients x %d ops = %d total ops per workload against %s:%d%n%n",
                clients, opsPerClient, totalOps, host, port);

        runWorkload("SET", (c, i) -> "SET cbench:" + c + ":" + i + " val:" + i);
        runWorkload("GET", (c, i) -> "GET cbench:" + c + ":" + i);
        runWorkload("DEL", (c, i) -> "DEL cbench:" + c + ":" + i);

        System.out.println("\nConcurrent benchmark complete.");
    }

    private void runWorkload(String name, CommandFactory factory) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(clients);
        List<Callable<long[]>> tasks = new ArrayList<>();

        for (int c = 0; c < clients; c++) {
            final int clientId = c;
            tasks.add(() -> {
                long[] latencies = new long[opsPerClient];
                try (ElysiumClient client = new ElysiumClient(host, port)) {
                    client.connect();
                    for (int i = 0; i < opsPerClient; i++) {
                        String cmd = factory.create(clientId, i);
                        long start = System.nanoTime();
                        String response = client.sendAndReceive(cmd);
                        long end = System.nanoTime();
                        if (response == null) {
                            throw new IOException("Connection closed during " + name
                                    + " (client " + clientId + ", op " + i + ")");
                        }
                        latencies[i] = end - start;
                    }
                }
                return latencies;
            });
        }

        long wallStart = System.nanoTime();
        List<Future<long[]>> futures = pool.invokeAll(tasks);
        long wallElapsedNanos = System.nanoTime() - wallStart;
        pool.shutdown();

        int totalOps = clients * opsPerClient;
        long[] allLatencies = new long[totalOps];
        int offset = 0;
        for (Future<long[]> future : futures) {
            long[] chunk = future.get();
            System.arraycopy(chunk, 0, allLatencies, offset, chunk.length);
            offset += chunk.length;
        }

        double totalSeconds = wallElapsedNanos / 1_000_000_000.0;
        double opsPerSec = totalOps / totalSeconds;

        Arrays.sort(allLatencies);
        double avgMs = Arrays.stream(allLatencies).average().orElse(0.0) / 1_000_000.0;
        double p50Ms = percentile(allLatencies, 50) / 1_000_000.0;
        double p95Ms = percentile(allLatencies, 95) / 1_000_000.0;
        double p99Ms = percentile(allLatencies, 99) / 1_000_000.0;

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
        String create(int clientId, int opIndex);
    }

    public static void main(String[] args) throws Exception {
        String host = args.length >= 1 ? args[0] : DEFAULT_HOST;
        int port = args.length >= 2 ? Integer.parseInt(args[1]) : DEFAULT_PORT;
        int clients = args.length >= 3 ? Integer.parseInt(args[2]) : DEFAULT_CLIENTS;
        int opsPerClient = args.length >= 4 ? Integer.parseInt(args[3]) : DEFAULT_OPS_PER_CLIENT;

        new ElysiumConcurrentBenchmark(host, port, clients, opsPerClient).run();
    }
}