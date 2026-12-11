package com.elysium.command;

public class CommandParser {

    public Command parse(String rawLine) {
        if (rawLine == null || rawLine.isBlank()) {
            throw new IllegalArgumentException("Command cannot be null or empty");
        }

        String trimmed = rawLine.trim();
        String[] parts = trimmed.split("\\s+", 3);
        String commandName = parts[0];

        CommandType type = CommandType.lookup(commandName);
        if (type == null) {
            throw new IllegalArgumentException("Unknown command: " + commandName);
        }

        switch (type) {
            case SET -> {
                if (parts.length < 3) {
                    throw new IllegalArgumentException("SET requires key and value");
                }
                return new Command(CommandType.SET, parts[1], parts[2]);
            }
            case GET -> {
                validateSingleKeyCommand(type, trimmed.split("\\s+"));
                return new Command(CommandType.GET, parts[1]);
            }
            case DEL -> {
                validateSingleKeyCommand(type, trimmed.split("\\s+"));
                return new Command(CommandType.DEL, parts[1]);
            }
            case EXISTS -> {
                validateSingleKeyCommand(type, trimmed.split("\\s+"));
                return new Command(CommandType.EXISTS, parts[1]);
            }
            case INCR -> {
                validateSingleKeyCommand(type, trimmed.split("\\s+"));
                return new Command(CommandType.INCR, parts[1]);
            }
            case DECR -> {
                validateSingleKeyCommand(type, trimmed.split("\\s+"));
                return new Command(CommandType.DECR, parts[1]);
            }
            default -> throw new IllegalArgumentException("Unsupported command: " + commandName);
        }
    }

    public static Command parseCommand(String rawLine) {
        return new CommandParser().parse(rawLine);
    }

    private void validateSingleKeyCommand(CommandType type, String[] tokens) {
        if (tokens.length < 2) {
            throw new IllegalArgumentException(type.name() + " requires a key");
        }
        if (tokens.length > 2) {
            throw new IllegalArgumentException(type.name() + " expects exactly 1 argument");
        }
    }
}
