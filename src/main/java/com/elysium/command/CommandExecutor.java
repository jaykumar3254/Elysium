
package com.elysium.command;

import com.elysium.protocol.Response;
import com.elysium.storage.DataStore;
import com.elysium.storage.MemoryStore;
import com.elysium.metrics.MemoryMetrics;
import java.util.Objects;

public class CommandExecutor {

    private final DataStore dataStore;
    private final CommandParser parser;
    private final MemoryMetrics metrics;

    public CommandExecutor(DataStore dataStore) {
        this(dataStore, new CommandParser(), new MemoryMetrics());
    }

    public CommandExecutor(DataStore dataStore, CommandParser parser) {
        this(dataStore, parser, new MemoryMetrics());
    }

    public CommandExecutor(
            DataStore dataStore,
            CommandParser parser,
            MemoryMetrics metrics
    ) {
        this.dataStore = Objects.requireNonNull(
                dataStore, "DataStore cannot be null");

        this.parser = Objects.requireNonNull(
                parser, "CommandParser cannot be null");

        this.metrics = Objects.requireNonNull(
                metrics, "MemoryMetrics cannot be null");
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
                metrics.incrementSetCount();
                dataStore.set(command.getKey(), command.getValue());
                return Response.ok();
            }
            case GET -> {
                metrics.incrementGetCount();
                String value = dataStore.get(command.getKey());
                return value != null ? value : Response.notFound();
            }
            case DEL -> {
                metrics.incrementDelCount();
                boolean existed = dataStore.exists(command.getKey());
                dataStore.delete(command.getKey());
                return Response.integer(existed ? 1 : 0);
            }
            case EXISTS -> {
                return Response.integer(dataStore.exists(command.getKey()) ? 1 : 0);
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
            case INCR -> {
                metrics.incrementIncrCount();
                return Response.integer(dataStore.increment(command.getKey()));
            }
            case DECR -> {
                metrics.incrementDecrCount();
                return Response.integer(dataStore.decrement(command.getKey()));
            }
            case EXPIRE -> {
                long seconds = Long.parseLong(command.getValue());
                metrics.incrementExpireCount();

                return Response.integer(
                        dataStore.expire(command.getKey(), seconds));
            }
            case TTL -> {
                return Response.integer(dataStore.ttl(command.getKey()));
            }
            case INFO -> {
                return buildInfo();
            }
            
            default -> throw new UnsupportedOperationException(
                    "Unsupported command type: " + command.getType());
        }
    }
    private String buildInfo() {
        StringBuilder info = new StringBuilder();

        info.append("# Server\n");
        info.append("elysium_version:0.1.0\n");

        info.append("\n# Memory\n");

        if (dataStore instanceof MemoryStore memoryStore) {
            info.append("used_memory:")
                    .append(memoryStore.getEstimatedMemoryUsageBytes())
                    .append("\n");

            info.append("total_keys:")
                    .append(memoryStore.getTotalKeyCount())
                    .append("\n");
        } else {
            info.append("used_memory:unknown\n");
            info.append("total_keys:unknown\n");
        }

        info.append("\n# Stats\n");
        info.append("total_commands_get:")
                .append(metrics.getGetCount()).append("\n");
        info.append("total_commands_set:")
                .append(metrics.getSetCount()).append("\n");
        info.append("total_commands_del:")
                .append(metrics.getDelCount()).append("\n");
        info.append("total_commands_incr:")
                .append(metrics.getIncrCount()).append("\n");
        info.append("total_commands_decr:")
                .append(metrics.getDecrCount()).append("\n");
        info.append("total_commands_expire:")
                .append(metrics.getExpireCount()).append("\n");

        info.append("\n# Clients\n");
        info.append("connected_clients:")
                .append(metrics.getActiveConnections());

        return info.toString();
    }
    public DataStore getDataStore() {
        return dataStore;
    }

    public CommandParser getParser() {
        return parser;
    }
    public MemoryMetrics getMetrics() {
    return metrics;
}
}
