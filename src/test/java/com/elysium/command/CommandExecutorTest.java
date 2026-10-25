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

    @Test
    void shouldExecuteGetForExistingKey() {
        executor.execute("SET fruit Apple");

        String response = executor.execute("GET fruit");

        assertEquals("Apple", response);
    }

    @Test
    void shouldExecuteGetForMissingKeyReturningNil() {
        String response = executor.execute("GET non_existing_key");

        assertEquals("(nil)", response);
    }

    @Test
    void shouldExecuteGetCaseInsensitively() {
        executor.execute("SET user:1 Bob");

        assertEquals("Bob", executor.execute("get user:1"));
        assertEquals("Bob", executor.execute("Get user:1"));
    }

    @Test
    void shouldExecuteGetForParsedCommand() {
        store.set("lang", "Java");
        Command getCmd = new Command(CommandType.GET, "lang");

        String response = executor.execute(getCmd);

        assertEquals("Java", response);
    }

    @Test
    void shouldRetrieveMultiWordValueWithGet() {
        executor.execute("SET quote Build Your Own Redis in Java");

        assertEquals("Build Your Own Redis in Java", executor.execute("GET quote"));
    }

    @Test
    void shouldReflectUpdatesWhenKeyIsOverwritten() {
        executor.execute("SET counter 1");
        assertEquals("1", executor.execute("GET counter"));

        executor.execute("SET counter 2");
        assertEquals("2", executor.execute("GET counter"));
    }
}
