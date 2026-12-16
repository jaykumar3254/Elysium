package com.elysium.command;

import com.elysium.metrics.MemoryMetrics;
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

    @Test
    void shouldExecuteDelForExistingKeyAndReturnOne() {
        executor.execute("SET fruit Apple");
        assertEquals("Apple", executor.execute("GET fruit"));

        String response = executor.execute("DEL fruit");

        assertEquals("1", response);
        assertEquals("(nil)", executor.execute("GET fruit"));
        assertFalse(store.exists("fruit"));
    }

    @Test
    void shouldExecuteDelForMissingKeyAndReturnZero() {
        String response = executor.execute("DEL non_existing_key");

        assertEquals("0", response);
    }

    @Test
    void shouldExecuteDelCaseInsensitively() {
        executor.execute("SET user:1 Bob");

        assertEquals("1", executor.execute("del user:1"));
        assertNull(store.get("user:1"));
    }

    @Test
    void shouldExecuteDelForParsedCommandDirectly() {
        store.set("lang", "Java");
        Command delCmd = new Command(CommandType.DEL, "lang");

        String response = executor.execute(delCmd);

        assertEquals("1", response);
        assertNull(store.get("lang"));
    }

    @Test
    void shouldReturnZeroWhenDeletingSameKeyTwice() {
        executor.execute("SET key value");

        assertEquals("1", executor.execute("DEL key"));
        assertEquals("0", executor.execute("DEL key"));
    }

    @Test
    void shouldNotAffectOtherKeysWhenOneKeyIsDeleted() {
        executor.execute("SET k1 v1");
        executor.execute("SET k2 v2");

        assertEquals("1", executor.execute("DEL k1"));
        assertEquals("(nil)", executor.execute("GET k1"));
        assertEquals("v2", executor.execute("GET k2"));
    }

    @Test
    void shouldExecuteExistsForExistingKeyAndReturnOne() {
        executor.execute("SET fruit Apple");

        String response = executor.execute("EXISTS fruit");

        assertEquals("1", response);
    }

    @Test
    void shouldExecuteExistsForMissingKeyAndReturnZero() {
        String response = executor.execute("EXISTS non_existing_key");

        assertEquals("0", response);
    }

    @Test
    void shouldExecuteExistsCaseInsensitively() {
        executor.execute("SET user:1 Bob");

        assertEquals("1", executor.execute("exists user:1"));
        assertEquals("1", executor.execute("Exists user:1"));
    }

    @Test
    void shouldExecuteExistsForParsedCommandDirectly() {
        store.set("lang", "Java");
        Command existsCmd = new Command(CommandType.EXISTS, "lang");

        String response = executor.execute(existsCmd);

        assertEquals("1", response);
    }

    @Test
    void shouldReturnZeroForExistsAfterKeyIsDeleted() {
        executor.execute("SET key value");
        assertEquals("1", executor.execute("EXISTS key"));

        executor.execute("DEL key");
        assertEquals("0", executor.execute("EXISTS key"));
    }

    @Test
    void shouldReturnOneForExistsAcrossMultipleKeys() {
        executor.execute("SET a 1");
        executor.execute("SET b 2");

        assertEquals("1", executor.execute("EXISTS a"));
        assertEquals("1", executor.execute("EXISTS b"));
        assertEquals("0", executor.execute("EXISTS c"));
    }

    @Test
    void shouldReturnFormattedErrorForUnknownCommand() {
        String response = executor.execute("UNKNOWN_CMD foo bar");

        assertTrue(response.startsWith("ERR "));
        assertTrue(response.contains("Unknown command"));
    }

    @Test
    void shouldReturnFormattedErrorForMissingSyntax() {
        String res1 = executor.execute("SET");
        assertTrue(res1.startsWith("ERR "));

        String res2 = executor.execute("GET");
        assertTrue(res2.startsWith("ERR "));

        String res3 = executor.execute("DEL");
        assertTrue(res3.startsWith("ERR "));

        String res4 = executor.execute("EXISTS");
        assertTrue(res4.startsWith("ERR "));
    }

    @Test
    void shouldReturnFormattedErrorForBlankOrNullCommand() {
        String res = executor.execute("   ");
        assertTrue(res.startsWith("ERR "));
    }

@Test
void shouldExecuteIncrForExistingKey() {
    executor.execute("SET counter 10");

    assertEquals("11", executor.execute("INCR counter"));
    assertEquals("11", store.get("counter"));
}

@Test
void shouldExecuteIncrForMissingKey() {
    assertEquals("1", executor.execute("INCR counter"));
    assertEquals("1", store.get("counter"));
}

@Test
void shouldExecuteRepeatedIncrements() {
    assertEquals("1", executor.execute("INCR counter"));
    assertEquals("2", executor.execute("INCR counter"));
    assertEquals("3", executor.execute("INCR counter"));
}

@Test
void shouldExecuteIncrCaseInsensitively() {
    assertEquals("1", executor.execute("incr counter"));
    assertEquals("2", executor.execute("Incr counter"));
}

@Test
void shouldReturnErrorForNonNumericIncrValue() {
    executor.execute("SET counter hello");

    String response = executor.execute("INCR counter");

    assertTrue(response.startsWith("ERR "));
    assertEquals("hello", store.get("counter"));
}

@Test
void shouldReturnErrorWhenIncrOverflows() {
    executor.execute("SET counter " + Long.MAX_VALUE);

    String response = executor.execute("INCR counter");

    assertTrue(response.startsWith("ERR "));
    assertEquals(String.valueOf(Long.MAX_VALUE), store.get("counter"));
}

@Test
void shouldReturnErrorForInvalidIncrArguments() {
    assertTrue(executor.execute("INCR").startsWith("ERR "));
    assertTrue(executor.execute("INCR counter extra").startsWith("ERR "));
}

@Test
void shouldExecuteDecrForExistingKey() {
    executor.execute("SET counter 10");

    assertEquals("9", executor.execute("DECR counter"));
    assertEquals("9", store.get("counter"));
}

@Test
void shouldExecuteDecrForMissingKey() {
    assertEquals("-1", executor.execute("DECR counter"));
    assertEquals("-1", store.get("counter"));
}

@Test
void shouldExecuteRepeatedDecrements() {
    assertEquals("-1", executor.execute("DECR counter"));
    assertEquals("-2", executor.execute("DECR counter"));
    assertEquals("-3", executor.execute("DECR counter"));
}

@Test
void shouldExecuteDecrCaseInsensitively() {
    executor.execute("SET counter 10");

    assertEquals("9", executor.execute("decr counter"));
    assertEquals("8", executor.execute("Decr counter"));
}

@Test
void shouldReturnErrorForNonNumericDecrValue() {
    executor.execute("SET counter hello");

    String response = executor.execute("DECR counter");

    assertTrue(response.startsWith("ERR "));
    assertEquals("hello", store.get("counter"));
}

@Test
void shouldReturnErrorWhenDecrUnderflows() {
    executor.execute("SET counter " + Long.MIN_VALUE);

    String response = executor.execute("DECR counter");

    assertTrue(response.startsWith("ERR "));
    assertEquals(String.valueOf(Long.MIN_VALUE), store.get("counter"));
}

@Test
void shouldReturnErrorForInvalidDecrArguments() {
    assertTrue(executor.execute("DECR").startsWith("ERR "));
    assertTrue(executor.execute("DECR counter extra").startsWith("ERR "));
}

@Test
void shouldExecuteExpireForExistingKey() {
    executor.execute("SET mykey hello");

    assertEquals("1", executor.execute("EXPIRE mykey 60"));
    assertEquals("hello", store.get("mykey"));
}

@Test
void shouldExecuteExpireForMissingKey() {
    assertEquals("0", executor.execute("EXPIRE missing 60"));
}

@Test
void shouldExecuteExpireCaseInsensitively() {
    executor.execute("SET mykey hello");

    assertEquals("1", executor.execute("expire mykey 60"));
}

@Test
void shouldExecuteExpireWithZeroSeconds() {
    executor.execute("SET mykey hello");

    assertEquals("1", executor.execute("EXPIRE mykey 0"));
}

@Test
void shouldExecuteExpireWithNegativeSeconds() {
    executor.execute("SET mykey hello");

    assertEquals("1", executor.execute("EXPIRE mykey -10"));
}

@Test
void shouldReturnErrorForInvalidExpireSeconds() {
    executor.execute("SET mykey hello");

    String response = executor.execute("EXPIRE mykey abc");

    assertTrue(response.startsWith("ERR "));
    assertEquals("hello", store.get("mykey"));
}

@Test
void shouldReturnErrorForInvalidExpireArguments() {
    assertTrue(executor.execute("EXPIRE").startsWith("ERR "));
    assertTrue(executor.execute("EXPIRE mykey").startsWith("ERR "));
    assertTrue(executor.execute("EXPIRE mykey 60 extra").startsWith("ERR "));
}
@Test
void ttlCommandShouldReturnMinusTwoForMissingKey() {
    assertEquals("-2", executor.execute("TTL missing"));
}

@Test
void ttlCommandShouldReturnMinusOneForPersistentKey() {
    executor.execute("SET name Elysium");

    assertEquals("-1", executor.execute("TTL name"));
}

@Test
void ttlCommandShouldReturnRemainingSeconds() {
    executor.execute("SET name Elysium");
    executor.execute("EXPIRE name 60");

    long ttl = Long.parseLong(executor.execute("TTL name"));

    assertTrue(ttl >= 58 && ttl <= 60);
}

@Test
void ttlCommandShouldReturnMinusTwoForExpiredKey() {
    executor.execute("SET name Elysium");
    executor.execute("EXPIRE name 0");

    assertEquals("-2", executor.execute("TTL name"));
    assertEquals("0", executor.execute("EXISTS name"));
}

@Test
void shouldTrackSetCommandCount() {
    executor.execute("SET name Elysium");
    executor.execute("SET version 1.0");
    executor.execute("SET status running");

    assertEquals(3L, executor.getMetrics().getSetCount());
}

@Test
void shouldTrackGetCommandCount() {
    executor.execute("SET name Elysium");

    executor.execute("GET name");
    executor.execute("GET missing");
    executor.execute("GET name");

    assertEquals(3L, executor.getMetrics().getGetCount());
}

@Test
void shouldTrackDelCommandCount() {
    executor.execute("SET name Elysium");

    executor.execute("DEL name");
    executor.execute("DEL missing");
    executor.execute("DEL name");

    assertEquals(3L, executor.getMetrics().getDelCount());
}

@Test
void shouldNotCountInvalidCommands() {
    executor.execute("SET");
    executor.execute("GET");
    executor.execute("DEL");

    assertEquals(0L, executor.getMetrics().getSetCount());
    assertEquals(0L, executor.getMetrics().getGetCount());
    assertEquals(0L, executor.getMetrics().getDelCount());
}

@Test
void shouldSupportSharedMemoryMetricsInstance() {
    MemoryMetrics metrics = new MemoryMetrics();

    CommandExecutor sharedExecutor =
            new CommandExecutor(store, new CommandParser(), metrics);

    sharedExecutor.execute("SET name Elysium");
    sharedExecutor.execute("GET name");
    sharedExecutor.execute("DEL name");

    assertEquals(1L, metrics.getSetCount());
    assertEquals(1L, metrics.getGetCount());
    assertEquals(1L, metrics.getDelCount());
}

@Test
void shouldTrackIncrCommandCount() {
    executor.execute("INCR counter");
    executor.execute("INCR counter");
    executor.execute("INCR missing");

    assertEquals(3L, executor.getMetrics().getIncrCount());
}

@Test
void shouldTrackDecrCommandCount() {
    executor.execute("DECR counter");
    executor.execute("DECR counter");

    assertEquals(2L, executor.getMetrics().getDecrCount());
}

@Test
void shouldTrackExpireCommandCount() {
    executor.execute("SET key value");

    executor.execute("EXPIRE key 60");
    executor.execute("EXPIRE missing 60");

    assertEquals(2L, executor.getMetrics().getExpireCount());
}

@Test
void shouldNotCountInvalidExpireArguments() {
    executor.execute("SET key value");
    executor.execute("EXPIRE key abc");
    executor.execute("EXPIRE key");

    assertEquals(0L, executor.getMetrics().getExpireCount());
}

@Test
void shouldTrackAllThreeCountersIndependently() {
    executor.execute("INCR counter");
    executor.execute("DECR counter");
    executor.execute("SET key value");
    executor.execute("EXPIRE key 60");

    assertEquals(1L, executor.getMetrics().getIncrCount());
    assertEquals(1L, executor.getMetrics().getDecrCount());
    assertEquals(1L, executor.getMetrics().getExpireCount());
}

@Test
void shouldReturnServerInformation() {
    MemoryStore store = new MemoryStore();
    CommandExecutor executor = new CommandExecutor(store);

    String response = executor.execute("INFO");

    assertTrue(response.contains("# Server"));
    assertTrue(response.contains("elysium_version:0.1.0"));
    assertTrue(response.contains("# Memory"));
    assertTrue(response.contains("# Stats"));
    assertTrue(response.contains("# Clients"));
}
@Test
void shouldReportCorrectTotalKeyCount() {
    MemoryStore store = new MemoryStore();
    CommandExecutor executor = new CommandExecutor(store);

    store.set("key1", "value1");
    store.set("key2", "value2");
    store.set("key3", "value3");

    String response = executor.execute("INFO");

    assertTrue(response.contains("total_keys:3"));
}
@Test
void shouldReportEstimatedMemoryUsage() {
    MemoryStore store = new MemoryStore();
    CommandExecutor executor = new CommandExecutor(store);

    store.set("a", "hello");
    store.set("b", "world");

    String response = executor.execute("INFO");

    // a + hello = 6 bytes
    // b + world = 6 bytes
    assertTrue(response.contains("used_memory:12"));
}
@Test
void shouldReportCommandCounters() {
    MemoryStore store = new MemoryStore();
    CommandExecutor executor = new CommandExecutor(store);

    executor.execute("SET name Jay");
    executor.execute("SET city Pune");
    executor.execute("GET name");
    executor.execute("DEL city");
    executor.execute("INCR counter");
    executor.execute("DECR counter");
    executor.execute("EXPIRE name 60");

    String response = executor.execute("INFO");

    assertTrue(response.contains("total_commands_set:2"));
    assertTrue(response.contains("total_commands_get:1"));
    assertTrue(response.contains("total_commands_del:1"));
    assertTrue(response.contains("total_commands_incr:1"));
    assertTrue(response.contains("total_commands_decr:1"));
    assertTrue(response.contains("total_commands_expire:1"));
}
@Test
void shouldReportActiveConnections() {
    MemoryMetrics metrics = new MemoryMetrics();
    MemoryStore store = new MemoryStore();

    CommandExecutor executor = new CommandExecutor(
            store,
            new CommandParser(),
            metrics
    );

    metrics.incrementActiveConnections();
    metrics.incrementActiveConnections();

    String response = executor.execute("INFO");

    assertTrue(response.contains("connected_clients:2"));
}
@Test
void shouldRejectInfoWithArguments() {
    CommandExecutor executor =
            new CommandExecutor(new MemoryStore());

    String response = executor.execute("INFO something");

    assertTrue(response.startsWith("ERR "));
}

@Test
void shouldReportZeroKeysAndMemoryForEmptyStore() {
    String response = executor.execute("INFO");

    assertTrue(response.contains("total_keys:0"));
    assertTrue(response.contains("used_memory:0"));
}

@Test
void shouldExcludeExpiredKeysFromMemoryMetrics() {
    store.set("permanent", "value");
    store.set("temporary", "value");
    store.expire("temporary", 0);

    String response = executor.execute("INFO");

    assertTrue(response.contains("total_keys:1"));
    assertTrue(response.contains("used_memory:14"));
}

@Test
void shouldNeverAllowActiveConnectionsBelowZero() {
    MemoryMetrics metrics = new MemoryMetrics();

    metrics.decrementActiveConnections();
    metrics.decrementActiveConnections();

    assertEquals(0L, metrics.getActiveConnections());
}

}
