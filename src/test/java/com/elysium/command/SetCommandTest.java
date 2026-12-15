
package com.elysium.command;

import com.elysium.storage.MemoryStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SetCommandTest {

    private CommandExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new CommandExecutor(new MemoryStore());
    }

    @Test
    void saddShouldAddMembers() {
        assertEquals("3", executor.execute("SADD fruits apple banana cherry"));
    }

    @Test
    void saddShouldIgnoreDuplicates() {
        executor.execute("SADD fruits apple banana");

        assertEquals("0", executor.execute("SADD fruits apple banana"));
        assertEquals("1", executor.execute("SADD fruits apple cherry"));
    }

    @Test
    void sremShouldRemoveMembers() {
        executor.execute("SADD fruits apple banana cherry");

        assertEquals("2", executor.execute("SREM fruits apple banana"));
        assertEquals("cherry", executor.execute("SMEMBERS fruits"));
    }

    @Test
    void sismemberShouldCheckMembership() {
        executor.execute("SADD fruits apple banana");

        assertEquals("1", executor.execute("SISMEMBER fruits apple"));
        assertEquals("0", executor.execute("SISMEMBER fruits mango"));
    }

    @Test
    void smembersShouldReturnAllMembers() {
        executor.execute("SADD fruits apple banana cherry");

        String result = executor.execute("SMEMBERS fruits");

        assertEquals("apple banana cherry", result);
    }

    @Test
    void missingSetShouldReturnEmptyMembers() {
        assertEquals("", executor.execute("SMEMBERS missing"));
    }

    @Test
    void wrongTypeShouldReturnError() {
        executor.execute("SET name Alfred");

        assertTrue(executor.execute("SADD name value").startsWith("ERR "));
        assertTrue(executor.execute("SMEMBERS name").startsWith("ERR "));
    }

    @Test
    void removingLastMemberShouldDeleteSetKey() {
        executor.execute("SADD fruits apple");

        assertEquals("1", executor.execute("SREM fruits apple"));
        assertEquals("0", executor.execute("EXISTS fruits"));
    }
}
