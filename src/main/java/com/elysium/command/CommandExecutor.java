package com.elysium.command;

import com.elysium.storage.DataStore;

import java.util.Objects;

public class CommandExecutor {

    private final DataStore dataStore;
    private final CommandParser parser;

    public CommandExecutor(DataStore dataStore) {
        this(dataStore, new CommandParser());
    }

    public CommandExecutor(DataStore dataStore, CommandParser parser) {
        this.dataStore = Objects.requireNonNull(dataStore, "DataStore cannot be null");
        this.parser = Objects.requireNonNull(parser, "CommandParser cannot be null");
    }

    public String execute(String rawCommand) {
        Command command = parser.parse(rawCommand);
        return execute(command);
    }

    public String execute(Command command) {
        if (command == null) {
            throw new IllegalArgumentException("Command cannot be null");
        }

        switch (command.getType()) {
            case SET -> {
                dataStore.set(command.getKey(), command.getValue());
                return "OK";
            }
            case GET -> {
                String value = dataStore.get(command.getKey());
                return value != null ? value : "(nil)";
            }
            case DEL -> {
                boolean existed = dataStore.exists(command.getKey());
                dataStore.delete(command.getKey());
                return existed ? "1" : "0";
            }
            case EXISTS -> {
                return dataStore.exists(command.getKey()) ? "1" : "0";
            }
            default -> throw new UnsupportedOperationException(
                    "Unsupported command type: " + command.getType());
        }
    }

    public DataStore getDataStore() {
        return dataStore;
    }

    public CommandParser getParser() {
        return parser;
    }
}
