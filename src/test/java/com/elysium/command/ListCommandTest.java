
package com.elysium.command;

import com.elysium.storage.MemoryStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ListCommandTest {

    private CommandExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new CommandExecutor(new MemoryStore());
    }

    @Test
    void lpushShouldInsertValuesAtBeginning() {
        assertEquals("3", executor.execute("LPUSH fruits apple banana cherry"));

        assertEquals(
                "cherry banana apple",
                executor.execute("LRANGE fruits 0 -1")
        );
    }

    @Test
    void rpushShouldInsertValuesAtEnd() {
        executor.execute("RPUSH fruits apple banana");

        assertEquals("3", executor.execute("RPUSH fruits cherry"));

        assertEquals(
                "apple banana cherry",
                executor.execute("LRANGE fruits 0 -1")
        );
    }

    @Test
    void lpopShouldRemoveFirstElement() {
        executor.execute("RPUSH fruits apple banana cherry");

        assertEquals("apple", executor.execute("LPOP fruits"));

        assertEquals(
                "banana cherry",
                executor.execute("LRANGE fruits 0 -1")
        );
    }

    @Test
    void rpopShouldRemoveLastElement() {
        executor.execute("RPUSH fruits apple banana cherry");

        assertEquals("cherry", executor.execute("RPOP fruits"));

        assertEquals(
                "apple banana",
                executor.execute("LRANGE fruits 0 -1")
        );
    }

    @Test
    void llenShouldReturnListSize() {
        executor.execute("RPUSH fruits apple banana");

        assertEquals("2", executor.execute("LLEN fruits"));
    }

    @Test
    void lrangeShouldSupportNegativeIndexes() {
        executor.execute("RPUSH fruits apple banana cherry date");

        assertEquals(
                "cherry date",
                executor.execute("LRANGE fruits -2 -1")
        );
    }

    @Test
    void lpopShouldReturnNotFoundForMissingKey() {
        assertEquals(
                executor.execute("GET missing"),
                executor.execute("LPOP missing")
        );
    }

    @Test
    void poppingLastElementShouldRemoveKey() {
        executor.execute("RPUSH fruits apple");

        assertEquals("apple", executor.execute("LPOP fruits"));
        assertEquals("0", executor.execute("EXISTS fruits"));
    }

    @Test
    void listCommandsShouldRejectWrongValueType() {
        executor.execute("SET name Alfred");

        assertTrue(executor.execute("LPUSH name value").startsWith("ERR"));
        assertTrue(executor.execute("LLEN name").startsWith("ERR"));
    }

    @Test
    void parserShouldRejectLpushWithoutValues() {
        assertTrue(executor.execute("LPUSH fruits").startsWith("ERR"));
    }

    @Test
    void parserShouldRejectInvalidLrangeArguments() {
        assertTrue(executor.execute("LRANGE fruits 0").startsWith("ERR"));
    }
}
