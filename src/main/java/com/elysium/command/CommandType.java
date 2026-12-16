
package com.elysium.command;

public enum CommandType {
    SET(2),
    GET(1),
    DEL(1),
    EXISTS(1),
    EXPIRE(2),
    TTL(1),
    INCR(1),
    DECR(1),

    LPUSH(2),
    RPUSH(2),
    LPOP(1),
    RPOP(1),
    LRANGE(3),
    LLEN(1),

    SADD(2),
    SREM(2),
    SISMEMBER(2),
    SMEMBERS(1),

    HSET(3),
    HGET(2),
    HDEL(2),
    HGETALL(1),

    INFO(0);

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
