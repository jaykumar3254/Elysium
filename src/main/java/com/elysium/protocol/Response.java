package com.elysium.protocol;

public class Response {

    public static final String OK = "OK";
    public static final String NOT_FOUND = "(nil)";
    public static final String ERROR_PREFIX = "ERR ";

    public static String ok() {
        return OK;
    }

    public static String notFound() {
        return NOT_FOUND;
    }

    public static String error(String message) {
        if (message == null || message.isBlank()) {
            return "ERR unknown error";
        }
        if (message.startsWith("ERR ") || message.startsWith("ERROR: ")) {
            return message;
        }
        return "ERR " + message;
    }

    public static String integer(long value) {
        return String.valueOf(value);
    }
}
