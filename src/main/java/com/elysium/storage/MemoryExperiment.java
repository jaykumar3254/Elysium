package com.elysium.storage;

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

    
}
