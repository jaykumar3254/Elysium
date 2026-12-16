
package com.elysium.config;

public final class MemoryConfig {

    public static final long DEFAULT_MAX_MEMORY_BYTES =
            512L * 1024 * 1024;

    public static final double MEMORY_WARNING_THRESHOLD = 75.0;
    public static final double MEMORY_CRITICAL_THRESHOLD = 90.0;

    private final long maxMemoryBytes;

    public MemoryConfig(long maxMemoryBytes) {
        if (maxMemoryBytes <= 0) {
            throw new IllegalArgumentException(
                    "Maximum memory must be greater than zero"
            );
        }

        this.maxMemoryBytes = maxMemoryBytes;
    }

    public static MemoryConfig fromSystemProperties() {
        long configuredLimit = Long.getLong(
                "elysium.max-memory-bytes",
                DEFAULT_MAX_MEMORY_BYTES
        );

        return new MemoryConfig(configuredLimit);
    }

    public long getMaxMemoryBytes() {
        return maxMemoryBytes;
    }

    public String getMemoryStatus(double usagePercent) {
        if (usagePercent >= MEMORY_CRITICAL_THRESHOLD) {
            return "critical";
        }

        if (usagePercent >= MEMORY_WARNING_THRESHOLD) {
            return "warning";
        }

        return "normal";
    }
}
