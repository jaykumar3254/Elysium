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

    public static void main(String[] args) {
        final int ENTRIES = 1_000;

        System.out.println("==================================================");
        System.out.println("   Elysium Memory Experiment: " + ENTRIES + " Entries");
        System.out.println("==================================================");

        // 1. Measure baseline memory usage before creating the map
        long beforeMemory = getUsedMemory();
        System.out.printf("Baseline JVM Heap Usage : %,d bytes (%.2f KB)%n",
                beforeMemory, beforeMemory / 1024.0);

        // 2. Populate the Map with 1,000 entries
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < ENTRIES; i++) {
            map.put("key:" + i, "value:" + i);
        }

        // 3. Measure memory usage after populating the map
        long afterMemory = getUsedMemory();
        long totalUsedBytes = afterMemory - beforeMemory;
        double bytesPerEntry = (double) totalUsedBytes / ENTRIES;

        // 4. Output results
        System.out.printf("Heap Usage After Insert : %,d bytes (%.2f KB)%n",
                afterMemory, afterMemory / 1024.0);
        System.out.println("--------------------------------------------------");
        System.out.printf("Total Map Memory Used   : %,d bytes (%.2f KB)%n",
                totalUsedBytes, totalUsedBytes / 1024.0);
        System.out.printf("Average Memory Per Entry: %.2f bytes%n",
                bytesPerEntry);
        System.out.println("Map verified entries    : " + map.size());
        System.out.println("==================================================");
    }
}
