
package com.elysium.command;

import java.util.Arrays;

public class CommandParser {

    public Command parse(String rawLine) {
        if (rawLine == null || rawLine.isBlank()) {
            throw new IllegalArgumentException("Command cannot be null or empty");
        }

        String trimmed = rawLine.trim();

        if (trimmed.startsWith("SET ") || trimmed.matches("(?i)^SET\\s+.*")) {
            String[] setParts = trimmed.split("\\s+", 3);

            if (setParts.length < 3) {
                throw new IllegalArgumentException("SET requires key and value");
            }

            return new Command(CommandType.SET, setParts[1], setParts[2]);
        }

        String[] parts = trimmed.split("\\s+");
        CommandType type = CommandType.lookup(parts[0]);

        if (type == null) {
            throw new IllegalArgumentException("Unknown command: " + parts[0]);
        }

        switch (type) {
            case LPUSH, RPUSH -> {
                if (parts.length < 3) {
                    throw new IllegalArgumentException(
                            type.name() + " requires a key and at least one value");
                }

                return new Command(
                        type,
                        parts[1],
                        Arrays.copyOfRange(parts, 2, parts.length)
                );
            }

            case LRANGE -> {
                if (parts.length != 4) {
                    throw new IllegalArgumentException(
                            "LRANGE requires key, start and stop");
                }

                return new Command(type, parts[1], parts[2], parts[3]);
            }

            case GET, DEL, EXISTS, TTL, INCR, DECR, LPOP, RPOP, LLEN -> {
                validateSingleKeyCommand(type, parts);
                return new Command(type, parts[1]);
            }
            case SADD, SREM -> {
                if (parts.length < 3) {
                    throw new IllegalArgumentException(
                            type.name() + " requires a key and at least one member");
                }

                return new Command(
                        type,
                        parts[1],
                        Arrays.copyOfRange(parts, 2, parts.length)
                );
            }

            case SISMEMBER -> {
                if (parts.length != 3) {
                    throw new IllegalArgumentException(
                            "SISMEMBER requires key and member");
                }

                return new Command(type, parts[1], parts[2]);
            }

            case SMEMBERS -> {
                validateSingleKeyCommand(type, parts);
                return new Command(type, parts[1]);
            }
                        case HSET -> {
                if (parts.length != 4) {
                    throw new IllegalArgumentException(
                            "HSET requires key, field and value");
                }

                return new Command(type, parts[1], parts[2], parts[3]);
            }

            case HGET, HDEL -> {
                if (parts.length != 3) {
                    throw new IllegalArgumentException(
                            type.name() + " requires key and field");
                }

                return new Command(type, parts[1], parts[2]);
            }

            case HGETALL -> {
                validateSingleKeyCommand(type, parts);
                return new Command(type, parts[1]);
            }
            case EXPIRE -> {
                if (parts.length != 3) {
                    throw new IllegalArgumentException(
                            "EXPIRE requires key and seconds");
                }

                try {
                    long seconds = Long.parseLong(parts[2]);
                    return new Command(type, parts[1], String.valueOf(seconds));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(
                            "EXPIRE seconds must be a valid integer");
                }
            }
            case INFO -> {
                if (parts.length != 1) {
                    throw new IllegalArgumentException(
                            "INFO does not accept arguments");
                }

                return new Command(type, null);
            }

            default -> throw new IllegalArgumentException(
                    "Unsupported command: " + type);
        }
    }

    public static Command parseCommand(String rawLine) {
        return new CommandParser().parse(rawLine);
    }

    private void validateSingleKeyCommand(
            CommandType type, String[] tokens) {

        if (tokens.length < 2) {
            throw new IllegalArgumentException(type.name() + " requires a key");
        }

        if (tokens.length > 2) {
            throw new IllegalArgumentException(
                    type.name() + " expects exactly 1 argument");
        }
    }
}
