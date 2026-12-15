
package com.elysium.model;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SetValueTest {

    @Test
    void shouldAddElement() {
        SetValue set = new SetValue();

        assertTrue(set.add("apple"));
        assertEquals(1, set.size());
    }

    @Test
    void shouldPreventDuplicateElements() {
        SetValue set = new SetValue();

        assertTrue(set.add("apple"));
        assertFalse(set.add("apple"));

        assertEquals(1, set.size());
    }

    @Test
    void shouldRemoveElement() {
        SetValue set = new SetValue();

        set.add("apple");

        assertTrue(set.remove("apple"));
        assertFalse(set.contains("apple"));
    }

    @Test
    void shouldReturnFalseWhenRemovingMissingElement() {
        SetValue set = new SetValue();

        assertFalse(set.remove("missing"));
    }

    @Test
    void shouldCheckMembership() {
        SetValue set = new SetValue();

        set.add("apple");

        assertTrue(set.contains("apple"));
        assertFalse(set.contains("banana"));
    }

    @Test
    void shouldReturnAllMembers() {
        SetValue set = new SetValue();

        set.add("apple");
        set.add("banana");
        set.add("cherry");

        assertEquals(
                Set.of("apple", "banana", "cherry"),
                set.members()
        );
    }

    @Test
    void shouldReturnIndependentSnapshot() {
        SetValue set = new SetValue();

        set.add("apple");

        Set<String> snapshot = set.members();
        set.add("banana");

        assertEquals(Set.of("apple"), snapshot);
        assertEquals(2, set.size());
    }

    @Test
    void shouldReturnCorrectSize() {
        SetValue set = new SetValue();

        set.add("apple");
        set.add("banana");
        set.remove("apple");

        assertEquals(1, set.size());
    }

    @Test
    void shouldRejectNullElements() {
        SetValue set = new SetValue();

        assertThrows(
                NullPointerException.class,
                () -> set.add(null)
        );
    }
}
