package com.elysium.cli;

import com.elysium.client.ElysiumClient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Interactive command-line interface (CLI) for connecting to an ElysiumServer
 * over TCP and executing commands.
 */
public class ElysiumCli {

    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 6379;
    private static final int MAX_HISTORY_SIZE = 100;

    private final String host;
    private final int port;
    private final List<String> history = new ArrayList<>();

    public ElysiumCli(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public List<String> getHistory() {
        return Collections.unmodifiableList(history);
    }

    void recordHistory(String command) {
        if (command == null || command.isBlank()) {
            return;
        }
        if (history.size() >= MAX_HISTORY_SIZE) {
            history.remove(0);
        }
        history.add(command);
    }

    String resolveHistoryShortcut(String input) {
        if ("!!".equals(input)) {
            if (history.isEmpty()) {
                return null;
            }
            return history.get(history.size() - 1);
        }

        if (input.startsWith("!") && input.length() > 1) {
            try {
                int index = Integer.parseInt(input.substring(1)) - 1;
                if (index >= 0 && index < history.size()) {
                    return history.get(index);
                }
            } catch (NumberFormatException ignored) {
                return null;
            }
            return null;
        }

        return input;
    }

    /**
     * Validates basic command arity and integer arguments on the client side.
     *
     * @return an error message if invalid, or {@code null} if valid.
     */
    String validateCommandSyntax(String command) {
        String[] parts = command.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return "ERR empty command. Type HELP for available commands.";
        }

        String name = parts[0].toUpperCase(Locale.ROOT);
        int args = parts.length - 1;

        return switch (name) {
            case "SET" -> args < 2 ? "ERR wrong number of arguments for 'SET'. Usage: SET <key> <value>" : null;
            case "GET", "DEL", "EXISTS", "INCR", "DECR", "TTL", "SMEMBERS", "HGETALL", "LPOP", "RPOP" ->
                    args != 1 ? "ERR wrong number of arguments for '" + name + "'. Usage: " + name + " <key>" : null;
            case "EXPIRE" -> {
                if (args != 2) {
                    yield "ERR wrong number of arguments for 'EXPIRE'. Usage: EXPIRE <key> <seconds>";
                }
                yield isInteger(parts[2]) ? null : "ERR seconds must be an integer. Usage: EXPIRE <key> <seconds>";
            }
            case "LPUSH", "RPUSH", "SADD", "SREM" ->
                    args < 2 ? "ERR wrong number of arguments for '" + name + "'. Usage: " + name + " <key> <value...>" : null;
            case "LRANGE" -> {
                if (args != 3) {
                    yield "ERR wrong number of arguments for 'LRANGE'. Usage: LRANGE <key> <start> <stop>";
                }
                yield (isInteger(parts[2]) && isInteger(parts[3]))
                        ? null
                        : "ERR start and stop must be integers. Usage: LRANGE <key> <start> <stop>";
            }
            case "SISMEMBER" ->
                    args != 2 ? "ERR wrong number of arguments for 'SISMEMBER'. Usage: SISMEMBER <key> <member>" : null;
            case "HSET" ->
                    args < 3 ? "ERR wrong number of arguments for 'HSET'. Usage: HSET <key> <field> <value>" : null;
            case "HGET" ->
                    args != 2 ? "ERR wrong number of arguments for 'HGET'. Usage: HGET <key> <field>" : null;
            case "AUTH" ->
                    args != 1 ? "ERR wrong number of arguments for 'AUTH'. Usage: AUTH <password>" : null;
            case "HELLO", "PING" -> null;
            
            default -> "ERR unknown command '" + name + "'. Type HELP for available commands.";
        };
    }

    private boolean isInteger(String value) {
        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private void printHistory() {
        if (history.isEmpty()) {
            System.out.println("(empty history)");
            return;
        }
        for (int i = 0; i < history.size(); i++) {
            System.out.println((i + 1) + "  " + history.get(i));
        }
    }

    private void printHelp() {
        System.out.println("""
                Elysium CLI Commands:
                  HELP                       Show this help message
                  INFO                       Show client connection and session info
                  HISTORY                    Show command history
                  !! / !n                    Repeat last command / command #n from history
                  QUIT / EXIT                Disconnect and close the CLI

                Key-Value & Numeric:
                  SET <key> <value>          Store a string value
                  GET <key>                  Retrieve a string value
                  DEL <key>                  Delete a key
                  EXISTS <key>               Check if a key exists
                  INCR <key>                 Increment an integer key
                  DECR <key>                 Decrement an integer key
                  EXPIRE <key> <seconds>     Set key expiration in seconds
                  TTL <key>                  Get remaining TTL in seconds

                Data Structures:
                  LPUSH / RPUSH <key> <val...>   Push elements to a list
                  LPOP / RPOP <key>              Pop an element from a list
                  LRANGE <key> <start> <stop>    Read a range from a list
                  SADD / SREM <key> <member...>  Add or remove set members
                  SMEMBERS <key>                 List all set members
                  SISMEMBER <key> <member>       Check set membership
                  HSET <key> <field> <value>     Set a hash field
                  HGET <key> <field>             Get a hash field
                  HGETALL <key>                  Get all fields and values in a hash
                """);
    }

    private void printInfo() {
        System.out.println("Server: " + host + ":" + port);
        System.out.println("History size: " + history.size() + "/" + MAX_HISTORY_SIZE);
        System.out.println("Built-ins: HELP, INFO, HISTORY, !!, !n, QUIT, EXIT");
    }

    public void start() {
        try (ElysiumClient client = new ElysiumClient(host, port);
             BufferedReader console = new BufferedReader(
                     new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            client.connect();
            System.out.println("Connected to ElysiumServer at " + host + ":" + port);
            System.out.println("Type HELP for available commands, or QUIT to exit.");

            while (true) {
                System.out.print("elysium> ");
                System.out.flush();

                String line = console.readLine();
                if (line == null) {
                    System.out.println();
                    break;
                }

                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }

                if ("HELP".equalsIgnoreCase(trimmed)) {
                    printHelp();
                    continue;
                }

                if ("INFO".equalsIgnoreCase(trimmed)) {
                    printInfo();
                    continue;
                }

                if ("HISTORY".equalsIgnoreCase(trimmed)) {
                    printHistory();
                    continue;
                }

                if ("QUIT".equalsIgnoreCase(trimmed) || "EXIT".equalsIgnoreCase(trimmed)) {
                    String response = client.sendAndReceive(trimmed);
                    System.out.println(response != null ? response : "OK");
                    break;
                }

                String command = trimmed;
                if (trimmed.startsWith("!")) {
                    String resolved = resolveHistoryShortcut(trimmed);
                    if (resolved == null) {
                        System.out.println("ERR history entry not found: " + trimmed);
                        continue;
                    }
                    command = resolved;
                    System.out.println(command);
                }

                String validationError = validateCommandSyntax(command);
                if (validationError != null) {
                    System.out.println(validationError);
                    continue;
                }

                recordHistory(command);

                String response = client.sendAndReceive(command);
                if (response == null) {
                    System.out.println("Connection closed by server.");
                    break;
                }

                System.out.println(response);
            }

        } catch (IOException e) {
            System.err.println("CLI error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        String host = DEFAULT_HOST;
        int port = DEFAULT_PORT;

        if (args.length >= 1) {
            host = args[0];
        }
        if (args.length >= 2) {
            try {
                port = Integer.parseInt(args[1]);
                if (port < 1 || port > 65535) {
                    System.err.println("Port must be between 1 and 65535: " + args[1]);
                    return;
                }
            } catch (NumberFormatException e) {
                System.err.println("Invalid port number: " + args[1]);
                return;
            }
        }

        new ElysiumCli(host, port).start();
    }
}