package com.elysium.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LRUEvictionPolicyTest {

    private LRUEvictionPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new LRUEvictionPolicy();
    }

    @Test
    void shouldReturnEmptyWhenNoKeysAreTracked() {
        assertTrue(policy.getLeastRecentlyUsedKey().isEmpty());
    }

    @Test
    void shouldTrackLeastRecentlyUsedKey() {
        policy.recordAccess("A");
        policy.recordAccess("B");
        policy.recordAccess("C");

        assertEquals("A", policy.getLeastRecentlyUsedKey().orElseThrow());
    }

    @Test
    void accessingKeyShouldMoveItToMostRecentlyUsedPosition() {
        policy.recordAccess("A");
        policy.recordAccess("B");
        policy.recordAccess("C");

        policy.recordAccess("A");

        assertEquals("B", policy.getLeastRecentlyUsedKey().orElseThrow());
    }

    @Test
    void updatingExistingKeyShouldNotIncreaseTrackedCount() {
        policy.recordAccess("A");
        policy.recordAccess("B");
        policy.recordAccess("A");

        assertEquals(2, policy.size());
    }

    @Test
    void shouldRemoveTrackedKey() {
        policy.recordAccess("A");
        policy.recordAccess("B");

        policy.remove("A");

        assertFalse(policy.contains("A"));
        assertEquals("B", policy.getLeastRecentlyUsedKey().orElseThrow());
    }

    @Test
    void shouldClearAllTrackedKeys() {
        policy.recordAccess("A");
        policy.recordAccess("B");

        policy.clear();

        assertEquals(0, policy.size());
        assertTrue(policy.getLeastRecentlyUsedKey().isEmpty());
    }

    @Test
    void shouldRejectNullKey() {
        assertThrows(
                IllegalArgumentException.class,
                () -> policy.recordAccess(null)
        );
    }
}