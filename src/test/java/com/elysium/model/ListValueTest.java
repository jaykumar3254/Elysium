
package com.elysium.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ListValueTest {

    @Test
    void addFirstShouldInsertAtBeginning() {
        ListValue list = new ListValue();

        list.addFirst("apple");
        list.addFirst("banana");

        assertEquals(List.of("banana", "apple"), list.range(0, -1));
    }

    @Test
    void addLastShouldInsertAtEnd() {
        ListValue list = new ListValue();

        list.addLast("apple");
        list.addLast("banana");

        assertEquals(List.of("apple", "banana"), list.range(0, -1));
    }

    @Test
    void removeFirstShouldRemoveFirstElement() {
        ListValue list = new ListValue();
        list.addLast("apple");
        list.addLast("banana");

        assertEquals("apple", list.removeFirst());
        assertEquals(List.of("banana"), list.range(0, -1));
    }

    @Test
    void removeLastShouldRemoveLastElement() {
        ListValue list = new ListValue();
        list.addLast("apple");
        list.addLast("banana");

        assertEquals("banana", list.removeLast());
        assertEquals(List.of("apple"), list.range(0, -1));
    }

    @Test
    void rangeShouldSupportNegativeIndexes() {
        ListValue list = new ListValue();

        list.addLast("a");
        list.addLast("b");
        list.addLast("c");
        list.addLast("d");

        assertEquals(List.of("c", "d"), list.range(-2, -1));
    }

    @Test
    void rangeShouldUseInclusiveStopIndex() {
        ListValue list = new ListValue();

        list.addLast("a");
        list.addLast("b");
        list.addLast("c");

        assertEquals(List.of("a", "b"), list.range(0, 1));
    }

    @Test
    void rangeShouldReturnEmptyForInvalidIndexes() {
        ListValue list = new ListValue();
        list.addLast("a");

        assertTrue(list.range(5, 10).isEmpty());
        assertTrue(list.range(1, 0).isEmpty());
    }

    @Test
    void emptyListShouldReturnNullWhenRemoving() {
        ListValue list = new ListValue();

        assertNull(list.removeFirst());
        assertNull(list.removeLast());
    }

    @Test
    void sizeShouldReflectChanges() {
        ListValue list = new ListValue();

        assertEquals(0, list.size());

        list.addLast("a");
        list.addLast("b");

        assertEquals(2, list.size());

        list.removeFirst();

        assertEquals(1, list.size());
    }
}
