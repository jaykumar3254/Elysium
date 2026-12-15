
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
            return execute(parser.parse(rawCommand));
        } catch (IllegalArgumentException e) {
            return Response.error(e.getMessage());
        } catch (Exception e) {
            return Response.error(e.getMessage());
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
                return Response.integer(dataStore.increment(command.getKey()));
            }
            case DECR -> {
                return Response.integer(dataStore.decrement(command.getKey()));
            }
            case LPUSH -> {
                return Response.integer(
                        dataStore.lpush(command.getKey(), command.getArguments()));
            }
            case RPUSH -> {
                return Response.integer(
                        dataStore.rpush(command.getKey(), command.getArguments()));
            }
            case LPOP -> {
                String value = dataStore.lpop(command.getKey());
                return value != null ? value : Response.notFound();
            }
            case RPOP -> {
                String value = dataStore.rpop(command.getKey());
                return value != null ? value : Response.notFound();
            }
            case LRANGE -> {
                int start = Integer.parseInt(command.getArguments().get(0));
                int stop = Integer.parseInt(command.getArguments().get(1));

                return String.join(" ", dataStore.lrange(
                        command.getKey(), start, stop));
            }
            case LLEN -> {
                return Response.integer(dataStore.llen(command.getKey()));
            }
            case SADD -> {
                return Response.integer(
                        dataStore.sadd(command.getKey(), command.getArguments()));
            }

            case SREM -> {
                return Response.integer(
                        dataStore.srem(command.getKey(), command.getArguments()));
            }

            case SISMEMBER -> {
                return Response.integer(
                        dataStore.sismember(
                                command.getKey(),
                                command.getValue()) ? 1 : 0);
            }

            case SMEMBERS -> {
                return String.join(" ", dataStore.smembers(command.getKey()));
            }
                        case HSET -> {
                return Response.integer(
                        dataStore.hset(
                                command.getKey(),
                                command.getArguments().get(0),
                                command.getArguments().get(1)
                        )
                );
            }

            case HGET -> {
                String value = dataStore.hget(
                        command.getKey(),
                        command.getValue()
                );

                return value != null ? value : Response.notFound();
            }

            case HDEL -> {
                return Response.integer(
                        dataStore.hdel(
                                command.getKey(),
                                command.getValue()
                        )
                );
            }

            case HGETALL -> {
                return dataStore.hgetall(command.getKey())
                        .entrySet()
                        .stream()
                        .map(entry -> entry.getKey() + " " + entry.getValue())
                        .reduce((first, second) -> first + " " + second)
                        .orElse("");
            }
            case EXPIRE -> {
                long seconds = Long.parseLong(command.getValue());

                return Response.integer(
                        dataStore.expire(command.getKey(), seconds));
            }
            case TTL -> {
                return Response.integer(dataStore.ttl(command.getKey()));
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
