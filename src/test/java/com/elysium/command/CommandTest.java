package com.elysium.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CommandTest {

    @Test
    void shouldLookupValidCommandsCaseInsensitively() {
        assertEquals(CommandType.SET, CommandType.lookup("SET"));
        assertEquals(CommandType.SET, CommandType.lookup("set"));
        assertEquals(CommandType.SET, CommandType.lookup("Set"));

        assertEquals(CommandType.GET, CommandType.lookup("GET"));
        assertEquals(CommandType.GET, CommandType.lookup("get"));

        assertEquals(CommandType.DEL, CommandType.lookup("DEL"));
        assertEquals(CommandType.DEL, CommandType.lookup("del"));

        assertEquals(CommandType.EXISTS, CommandType.lookup("EXISTS"));
        assertEquals(CommandType.EXISTS, CommandType.lookup("exists"));

        assertEquals(CommandType.DECR, CommandType.lookup("DECR"));
        assertEquals(CommandType.DECR, CommandType.lookup("decr"));
    }

    @Test
    void shouldReturnNullForUnknownOrInvalidCommands() {
        assertNull(CommandType.lookup("UNKNOWN"));
        assertNull(CommandType.lookup(""));
        assertNull(CommandType.lookup("   "));
        assertNull(CommandType.lookup(null));
    }

    @Test
    void shouldHaveExpectedArgumentCounts() {
        assertEquals(2, CommandType.SET.getExpectedArgumentCount());
        assertEquals(1, CommandType.GET.getExpectedArgumentCount());
        assertEquals(1, CommandType.DEL.getExpectedArgumentCount());
        assertEquals(1, CommandType.EXISTS.getExpectedArgumentCount());
        assertEquals(1, CommandType.INCR.getExpectedArgumentCount());
        assertEquals(1, CommandType.DECR.getExpectedArgumentCount());
    }

    @Test
    void shouldCreateCommandWithKeyAndValue() {
        Command command = new Command(CommandType.SET, "mykey", "myval");

        assertEquals(CommandType.SET, command.getType());
        assertEquals("mykey", command.getKey());
        assertEquals("myval", command.getValue());
    }

    @Test
    void shouldCreateCommandWithKeyOnly() {
        Command command = new Command(CommandType.GET, "mykey");

        assertEquals(CommandType.GET, command.getType());
        assertEquals("mykey", command.getKey());
        assertNull(command.getValue());
    }

    @Test
    void shouldVerifyEquality() {
        Command cmd1 = new Command(CommandType.SET, "key1", "val1");
        Command cmd2 = new Command(CommandType.SET, "key1", "val1");
        Command cmd3 = new Command(CommandType.GET, "key1");

        assertEquals(cmd1, cmd2);
        assertEquals(cmd1.hashCode(), cmd2.hashCode());
        assertNotEquals(cmd1, cmd3);
    }

    @Test
    void shouldCreateDecrCommandWithKeyOnly() {
        Command command = new Command(CommandType.DECR, "counter");

        assertEquals(CommandType.DECR, command.getType());
        assertEquals("counter", command.getKey());
        assertNull(command.getValue());
    }
}
