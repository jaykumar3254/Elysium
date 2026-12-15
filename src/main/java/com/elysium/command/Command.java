
package com.elysium.command;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class Command {

    private final CommandType type;
    private final String key;
    private final List<String> arguments;

    public Command(CommandType type, String key) {
        this(type, key, List.of());
    }

    public Command(CommandType type, String key, String... arguments) {
        this(type, key, Arrays.asList(arguments));
    }

    public Command(CommandType type, String key, List<String> arguments) {
        this.type = Objects.requireNonNull(type, "CommandType cannot be null");
        this.key = key;
        this.arguments = List.copyOf(arguments);
    }

    public CommandType getType() {
        return type;
    }

    public String getKey() {
        return key;
    }

    public String getValue() {
        return arguments.isEmpty() ? null : arguments.get(0);
    }

    public List<String> getArguments() {
        return arguments;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Command command = (Command) o;
        return type == command.type
                && Objects.equals(key, command.key)
                && Objects.equals(arguments, command.arguments);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, key, arguments);
    }

    @Override
    public String toString() {
        return "Command{" +
                "type=" + type +
                ", key='" + key + '\'' +
                ", arguments=" + arguments +
                '}';
    }
}
