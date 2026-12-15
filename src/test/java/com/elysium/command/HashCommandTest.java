package com.elysium.command;

import com.elysium.storage.MemoryStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HashCommandTest {

    private CommandExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new CommandExecutor(new MemoryStore());
    }

    @Test
    void shouldSetNewHashField() {
        assertEquals("1", executor.execute("HSET user:1 name Jay"));
    }

    @Test
    void shouldReturnZeroWhenUpdatingExistingField() {
        executor.execute("HSET user:1 name Jay");

        assertEquals("0", executor.execute("HSET user:1 name Klaus"));
        assertEquals("Klaus", executor.execute("HGET user:1 name"));
    }

    @Test
    void shouldGetExistingField() {
        executor.execute("HSET user:1 name Jay");

        assertEquals("Jay", executor.execute("HGET user:1 name"));
    }

    @Test
    void shouldReturnNilForMissingField() {
        assertEquals("(nil)", executor.execute("HGET user:1 name"));
    }

    @Test
    void shouldDeleteExistingField() {
        executor.execute("HSET user:1 name Jay");

        assertEquals("1", executor.execute("HDEL user:1 name"));
        assertEquals("(nil)", executor.execute("HGET user:1 name"));
    }

    @Test
    void shouldReturnZeroWhenDeletingMissingField() {
        assertEquals("0", executor.execute("HDEL user:1 name"));
    }

    @Test
    void shouldReturnAllHashFields() {
        executor.execute("HSET user:1 name Jay");
        executor.execute("HSET user:1 age 21");

        String result = executor.execute("HGETALL user:1");

        assertTrue(result.contains("name Jay"));
        assertTrue(result.contains("age 21"));
    }

    @Test
    void shouldReturnEmptyResultForMissingHash() {
        assertEquals("", executor.execute("HGETALL missing"));
    }

    @Test
    void shouldRemoveKeyWhenLastFieldIsDeleted() {
        executor.execute("HSET user:1 name Jay");

        assertEquals("1", executor.execute("HDEL user:1 name"));
        assertEquals("0", executor.execute("EXISTS user:1"));
    }

    @Test
    void shouldRejectWrongType() {
        executor.execute("SET user:1 Jay");

        assertTrue(executor.execute("HGET user:1 name")
                .contains("WRONGTYPE"));
    }

    @Test
    void shouldRejectInvalidHsetSyntax() {
        assertTrue(executor.execute("HSET user:1 name")
                .startsWith("ERR"));
    }

    @Test
    void shouldRejectInvalidHgetSyntax() {
        assertTrue(executor.execute("HGET user:1")
                .startsWith("ERR"));
    }
}