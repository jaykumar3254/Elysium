package com.elysium.command;

import com.elysium.protocol.Response;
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
        try {
            Command command = parser.parse(rawCommand);
            return execute(command);
        } catch (IllegalArgumentException e) {
            return Response.error(e.getMessage());
        } catch (Exception e) {
            return Response.error("unexpected error: " + e.getMessage());
        }
    }

    public String execute(Command command) {
        if (command == null) {
            throw new IllegalArgumentException("Command cannot be null");
        }

        switch (command.getType()) {
            case SET -> {
                dataStore.set(command.getKey(), command.getValue());
                return Response.ok();
            }
            case GET -> {
                String value = dataStore.get(command.getKey());
                return value != null ? value : Response.notFound();
            }
            case DEL -> {
                boolean existed = dataStore.exists(command.getKey());
                dataStore.delete(command.getKey());
                return Response.integer(existed ? 1 : 0);
            }
            case EXISTS -> {
                return Response.integer(dataStore.exists(command.getKey()) ? 1 : 0);
            }
            case INCR -> {
                long newValue = dataStore.increment(command.getKey());
                return Response.integer(newValue);
            }
            case DECR -> {
                long newValue = dataStore.decrement(command.getKey());
                return Response.integer(newValue);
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
