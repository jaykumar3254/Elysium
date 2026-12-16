
package com.elysium.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MemoryConfigTest {

    private final MemoryConfig config =
            new MemoryConfig(1000);

    @Test
    void shouldReturnNormalBelowWarningThreshold() {
        assertEquals("normal", config.getMemoryStatus(74.99));
    }

    @Test
    void shouldReturnWarningAtWarningThreshold() {
        assertEquals("warning", config.getMemoryStatus(75.0));
    }

    @Test
    void shouldReturnWarningBelowCriticalThreshold() {
        assertEquals("warning", config.getMemoryStatus(89.99));
    }

    @Test
    void shouldReturnCriticalAtCriticalThreshold() {
        assertEquals("critical", config.getMemoryStatus(90.0));
    }

    @Test
    void shouldReturnCriticalAboveCriticalThreshold() {
        assertEquals("critical", config.getMemoryStatus(100.0));
    }
}
