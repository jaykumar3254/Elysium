package com.elysium.command;

import com.elysium.storage.MemoryStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandExecutorTest {

    private MemoryStore store;
    private CommandExecutor executor;

    @BeforeEach
    void setUp() {
        store = new MemoryStore();
        executor = new CommandExecutor(store);
    }

    @Test
    void shouldExecuteRawSetCommandAndStoreInMemoryStore() {
        String response = executor.execute("SET name Elysium");

        assertEquals("OK", response);
        assertEquals("Elysium", store.get("name"));
    }

    @Test
    void shouldExecuteSetCommandWithMultiWordValue() {
        String response = executor.execute("SET status System is running smoothly");

        assertEquals("OK", response);
        assertEquals("System is running smoothly", store.get("status"));
    }

    @Test
    void shouldOverwriteExistingKeyInStoreViaSetCommand() {
        executor.execute("SET score 10");
        assertEquals("10", store.get("score"));

        String response = executor.execute("SET score 20");
        assertEquals("OK", response);
        assertEquals("20", store.get("score"));
    }

    @Test
    void shouldExecuteParsedCommandDirectly() {
        Command command = new Command(CommandType.SET, "env", "production");
        String response = executor.execute(command);

        assertEquals("OK", response);
        assertEquals("production", store.get("env"));
    }

    @Test
    void shouldProvideAccessToDataStoreAndParser() {
        assertSame(store, executor.getDataStore());
        assertNotNull(executor.getParser());
    }

    @Test
    void shouldThrowExceptionWhenExecutingNullCommand() {
        assertThrows(IllegalArgumentException.class, () -> executor.execute((Command) null));
    }
}
