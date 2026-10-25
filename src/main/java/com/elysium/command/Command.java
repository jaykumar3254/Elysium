package com.elysium.command;

import java.util.Objects;

public class Command {

    private final CommandType type;
    private final String key;
    private final String value;

    public Command(CommandType type, String key) {
        this(type, key, null);
    }

    public Command(CommandType type, String key, String value) {
        this.type = Objects.requireNonNull(type, "CommandType cannot be null");
        this.key = key;
        this.value = value;
    }

    public CommandType getType() {
        return type;
    }

    public String getKey() {
        return key;
    }

    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Command command = (Command) o;
        return type == command.type &&
                Objects.equals(key, command.key) &&
                Objects.equals(value, command.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, key, value);
    }

    @Override
    public String toString() {
        return "Command{" +
                "type=" + type +
                ", key='" + key + '\'' +
                ", value='" + value + '\'' +
                '}';
    }
}
