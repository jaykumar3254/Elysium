
package com.elysium.command;

public enum CommandType {
    SET(2),
    GET(1),
    DEL(1),
    EXISTS(1),
    INCR(1),
    DECR(1);

    private final int expectedArgumentCount;

    CommandType(int expectedArgumentCount) {
        this.expectedArgumentCount = expectedArgumentCount;
    }

    public int getExpectedArgumentCount() {
        return expectedArgumentCount;
    }

    public static CommandType lookup(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }

        try {
            return CommandType.valueOf(name.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
