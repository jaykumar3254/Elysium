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
