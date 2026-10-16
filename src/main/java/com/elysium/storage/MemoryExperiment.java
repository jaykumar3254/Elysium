package com.elysium.storage;

import java.util.HashMap;
import java.util.Map;

public class MemoryExperiment {
    // This method helps to get the used memory by the JVM
    private static long getUsedMemory() {
        Runtime runtime = Runtime.getRuntime();
        System.gc();
        try {
            Thread.sleep(100);
        } catch (InterruptedException ignored) {}
        return runtime.totalMemory() - runtime.freeMemory();
    }
     private static void runExperiment(int entries) {
        // 1. Establish baseline memory before populating
        long beforeMemory = getUsedMemory();
        // 2. Measure insertion time and populate the map
        long startTime = System.currentTimeMillis();
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < entries; i++) {
            map.put("key:" + i, "value:" + i);
        }
        long elapsedTime = System.currentTimeMillis() - startTime;
        // 3. Measure memory after insertion
        long afterMemory = getUsedMemory();
        long totalUsedBytes = afterMemory - beforeMemory;
        double bytesPerEntry = (double) totalUsedBytes / entries;
        double memoryInMB = totalUsedBytes / (1024.0 * 1024.0);
        // 4. Print structured row in the comparison table
        System.out.printf("| %,10d | %,15d B | %8.2f MB | %10.2f B | %8d ms |%n",
                entries, totalUsedBytes, memoryInMB, bytesPerEntry, elapsedTime);
        // 5. Keep reference check to prevent JIT dead-code elimination, then clear
        if (map.size() != entries) {
            System.err.println("Warning: Incomplete map size!");
        }
        map.clear();
        map = null;
    }

    public static void main(String[] args) {
        int[] tiers = {1_000, 10_000, 100_000, 1_000_000};
        System.out.println("=========================================================================");
        System.out.println("               Elysium Memory Experiment (Task 8: 1K - 1M)               ");
        System.out.println("=========================================================================");
        System.out.printf("| %10s | %17s | %11s | %12s | %11s |%n",
                "Entries", "Total Memory", "Total (MB)", "Bytes/Entry", "Time");
        System.out.println("|------------|-------------------|-------------|--------------|-------------|");
        for (int count : tiers) {
            runExperiment(count);
        }
        System.out.println("=========================================================================");
    }
}
