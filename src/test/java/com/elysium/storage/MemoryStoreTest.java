
package com.elysium.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MemoryStoreTest {

    private MemoryStore store;

    @BeforeEach
    void setUp() {
        store = new MemoryStore();
    }

    @Test
    void getShouldReturnStoredValue() {
        store.set("name", "Elysium");

        assertEquals("Elysium", store.get("name"));
    }

    @Test
    void getShouldReturnNullForMissingKey() {
        assertNull(store.get("missing"));
    }

    @Test
    void deleteShouldRemoveKey() {
        store.set("name", "Elysium");

        store.delete("name");

        assertFalse(store.exists("name"));
        assertNull(store.get("name"));
    }

    @Test
    void deleteShouldNotFailForMissingKey() {
        assertDoesNotThrow(() -> store.delete("missing"));
    }

    @Test
    void existsShouldReturnTrueForExistingKey() {
        store.set("name", "Elysium");

        assertTrue(store.exists("name"));
    }

    @Test
    void existsShouldReturnFalseForMissingKey() {
        assertFalse(store.exists("missing"));
    }
    @Test
void setShouldStoreValue() {
    store.set("name", "Elysium");

    assertEquals("Elysium", store.get("name"));
}

@Test
void setShouldOverwriteExistingValue() {
    store.set("name", "OldValue");

    store.set("name", "NewValue");

    assertEquals("NewValue", store.get("name"));
}

@Test
void setShouldStoreMultipleKeysIndependently() {
    store.set("name", "Elysium");
    store.set("version", "1.0");

    assertEquals("Elysium", store.get("name"));
    assertEquals("1.0", store.get("version"));
}
}
