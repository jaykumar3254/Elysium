package com.elysium.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CommandParserTest {

    private CommandParser parser;

    @BeforeEach
    void setUp() {
        parser = new CommandParser();
    }

    @Test
    void shouldParseSetCommandWithSingleWordValue() {
        Command command = parser.parse("SET name Elysium");

        assertEquals(CommandType.SET, command.getType());
        assertEquals("name", command.getKey());
        assertEquals("Elysium", command.getValue());
    }

    @Test
    void shouldParseSetCommandWithMultiWordValue() {
        Command command = parser.parse("SET message Hello Beautiful World");

        assertEquals(CommandType.SET, command.getType());
        assertEquals("message", command.getKey());
        assertEquals("Hello Beautiful World", command.getValue());
    }

    @Test
    void shouldParseSetCommandCaseInsensitivelyAndHandleExtraWhitespace() {
        Command command = parser.parse("   set    user:100    Alice Smith   ");

        assertEquals(CommandType.SET, command.getType());
        assertEquals("user:100", command.getKey());
        assertEquals("Alice Smith", command.getValue());
    }

    @Test
    void shouldParseGetCommand() {
        Command command = parser.parse("GET name");

        assertEquals(CommandType.GET, command.getType());
        assertEquals("name", command.getKey());
        assertNull(command.getValue());
    }

    @Test
    void shouldParseGetCommandCaseInsensitively() {
        Command command = parser.parse("get user:100");

        assertEquals(CommandType.GET, command.getType());
        assertEquals("user:100", command.getKey());
    }

    @Test
    void shouldParseDelCommand() {
        Command command = parser.parse("DEL name");

        assertEquals(CommandType.DEL, command.getType());
        assertEquals("name", command.getKey());
        assertNull(command.getValue());
    }

    @Test
    void shouldParseExistsCommand() {
        Command command = parser.parse("EXISTS name");

        assertEquals(CommandType.EXISTS, command.getType());
        assertEquals("name", command.getKey());
        assertNull(command.getValue());
    }

    @Test
    void shouldThrowExceptionForNullOrBlankCommand() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse(null));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(""));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("    "));
    }

    @Test
    void shouldThrowExceptionForUnknownCommand() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> parser.parse("UNKNOWN key value"));

        assertTrue(ex.getMessage().contains("Unknown command"));
    }

    @Test
    void shouldThrowExceptionWhenSetMissingArguments() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse("SET"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("SET onlykey"));
    }

    @Test
    void shouldThrowExceptionWhenSingleKeyCommandMissingKey() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse("GET"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("DEL"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("EXISTS"));
    }

    @Test
    void shouldThrowExceptionWhenSingleKeyCommandHasExtraArguments() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse("GET key extra"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("DEL key extra"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse("EXISTS key extra"));
    }

    @Test
    void shouldSupportStaticParseCommandMethod() {
        Command command = CommandParser.parseCommand("GET testKey");

        assertEquals(CommandType.GET, command.getType());
        assertEquals("testKey", command.getKey());
    }

@Test
void shouldParseIncrCommand() {
    Command command = parser.parse("INCR counter");

    assertEquals(CommandType.INCR, command.getType());
    assertEquals("counter", command.getKey());
    assertNull(command.getValue());
}

@Test
void shouldParseIncrCommandCaseInsensitively() {
    Command command = parser.parse("incr counter");

    assertEquals(CommandType.INCR, command.getType());
    assertEquals("counter", command.getKey());
}

@Test
void shouldThrowExceptionWhenIncrMissingKey() {
    assertThrows(
            IllegalArgumentException.class,
            () -> parser.parse("INCR")
    );
}

@Test
void shouldThrowExceptionWhenIncrHasExtraArguments() {
    assertThrows(
            IllegalArgumentException.class,
            () -> parser.parse("INCR counter extra")
    );
}

@Test
void shouldParseDecrCommand() {
    Command command = parser.parse("DECR counter");

    assertEquals(CommandType.DECR, command.getType());
    assertEquals("counter", command.getKey());
    assertNull(command.getValue());
}

@Test
void shouldParseDecrCommandCaseInsensitively() {
    Command command = parser.parse("decr counter");

    assertEquals(CommandType.DECR, command.getType());
    assertEquals("counter", command.getKey());
}

@Test
void shouldThrowExceptionWhenDecrMissingKey() {
    assertThrows(
            IllegalArgumentException.class,
            () -> parser.parse("DECR")
    );
}

@Test
void shouldThrowExceptionWhenDecrHasExtraArguments() {
    assertThrows(
            IllegalArgumentException.class,
            () -> parser.parse("DECR counter extra")
    );
}

@Test
void shouldParseExpireCommand() {
    Command command = parser.parse("EXPIRE mykey 60");

    assertEquals(CommandType.EXPIRE, command.getType());
    assertEquals("mykey", command.getKey());
    assertEquals("60", command.getValue());
}

@Test
void shouldParseExpireCommandCaseInsensitively() {
    Command command = parser.parse("expire mykey 120");

    assertEquals(CommandType.EXPIRE, command.getType());
    assertEquals("mykey", command.getKey());
    assertEquals("120", command.getValue());
}

@Test
void shouldParseExpireWithNegativeSeconds() {
    Command command = parser.parse("EXPIRE mykey -10");

    assertEquals("-10", command.getValue());
}

@Test
void shouldThrowExceptionWhenExpireArgumentsAreMissing() {
    assertThrows(IllegalArgumentException.class,
            () -> parser.parse("EXPIRE"));

    assertThrows(IllegalArgumentException.class,
            () -> parser.parse("EXPIRE mykey"));
}

@Test
void shouldThrowExceptionWhenExpireHasExtraArguments() {
    assertThrows(IllegalArgumentException.class,
            () -> parser.parse("EXPIRE mykey 60 extra"));
}

@Test
void shouldThrowExceptionWhenExpireSecondsAreInvalid() {
    assertThrows(IllegalArgumentException.class,
            () -> parser.parse("EXPIRE mykey abc"));
}
@Test
void shouldParseTtlCommand() {
    Command command = parser.parse("TTL name");

    assertEquals(CommandType.TTL, command.getType());
    assertEquals("name", command.getKey());
}

@Test
void shouldParseTtlCommandCaseInsensitively() {
    Command command = parser.parse("ttl name");

    assertEquals(CommandType.TTL, command.getType());
}

@Test
void shouldRejectTtlWithoutKey() {
    assertThrows(
            IllegalArgumentException.class,
            () -> parser.parse("TTL")
    );
}

@Test
void shouldRejectTtlWithExtraArguments() {
    assertThrows(
            IllegalArgumentException.class,
            () -> parser.parse("TTL name extra")
    );
}
}
