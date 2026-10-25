package com.elysium.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResponseTest {

    @Test
    void shouldReturnStandardOkResponse() {
        assertEquals("OK", Response.ok());
        assertEquals("OK", Response.OK);
    }

    @Test
    void shouldReturnStandardNotFoundResponse() {
        assertEquals("(nil)", Response.notFound());
        assertEquals("(nil)", Response.NOT_FOUND);
    }

    @Test
    void shouldFormatErrorResponsesWithErrPrefix() {
        assertEquals("ERR Unknown command", Response.error("Unknown command"));
        assertEquals("ERR syntax error", Response.error("syntax error"));
    }

    @Test
    void shouldNotDoublePrefixExistingErrorMessages() {
        assertEquals("ERR Already formatted", Response.error("ERR Already formatted"));
        assertEquals("ERROR: Something failed", Response.error("ERROR: Something failed"));
    }

    @Test
    void shouldHandleNullOrBlankErrorMessage() {
        assertEquals("ERR unknown error", Response.error(null));
        assertEquals("ERR unknown error", Response.error(""));
        assertEquals("ERR unknown error", Response.error("   "));
    }

    @Test
    void shouldFormatIntegerResponses() {
        assertEquals("1", Response.integer(1));
        assertEquals("0", Response.integer(0));
        assertEquals("42", Response.integer(42));
    }
}
