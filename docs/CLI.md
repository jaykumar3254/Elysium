# Elysium CLI (`ElysiumCli`)

`ElysiumCli` is an interactive command-line client for connecting to an `ElysiumServer` over TCP, executing commands with client-side syntax validation, and navigating session history.

## 1. Starting the CLI

Start `ElysiumServer` first (default port `6379`), then run the CLI:

```bash
# Connect to default 127.0.0.1:6379
mvn exec:java -Dexec.mainClass="com.elysium.cli.ElysiumCli"

# Connect to a custom host and port
mvn exec:java -Dexec.mainClass="com.elysium.cli.ElysiumCli" -Dexec.args="127.0.0.1 6379"
```

Or run directly with `java`:

```bash
java -cp target/classes com.elysium.cli.ElysiumCli 127.0.0.1 6379
```

## 2. Built-in CLI Commands

| Command | Description |
| --- | --- |
| `HELP` | Displays all built-in and server commands with usage syntax. |
| `INFO` | Shows the current server (`host:port`), session history count, and built-in commands. |
| `HISTORY` | Prints numbered commands executed in the current session (up to 100 entries). |
| `!!` | Re-runs the most recent command from history. |
| `!n` | Re-runs command `#n` from `HISTORY` (e.g., `!2`). |
| `QUIT` / `EXIT` | Sends the quit command to the server and closes the CLI cleanly. |

## 3. Server Commands

### Key-Value & Numeric

| Command | Syntax | Description |
| --- | --- | --- |
| `SET` | `SET <key> <value>` | Store a string value (supports multi-word values). |
| `GET` | `GET <key>` | Retrieve a string value (`(nil)` if missing or expired). |
| `DEL` | `DEL <key>` | Delete a key (`1` if removed, `0` if not found). |
| `EXISTS` | `EXISTS <key>` | Check if a key exists (`1` or `0`). |
| `INCR` | `INCR <key>` | Increment an integer key by 1. |
| `DECR` | `DECR <key>` | Decrement an integer key by 1. |
| `EXPIRE` | `EXPIRE <key> <seconds>` | Set a key's time-to-live in integer seconds. |
| `TTL` | `TTL <key>` | Get remaining time-to-live in seconds. |

### Data Structures

| Command | Syntax | Description |
| --- | --- | --- |
| `LPUSH` / `RPUSH` | `LPUSH <key> <val...>` | Push one or more elements to the head/tail of a list. |
| `LPOP` / `RPOP` | `LPOP <key>` | Pop an element from the head/tail of a list. |
| `LRANGE` | `LRANGE <key> <start> <stop>` | Read elements from a list using integer start/stop indices. |
| `SADD` / `SREM` | `SADD <key> <member...>` | Add or remove one or more members from a set. |
| `SMEMBERS` | `SMEMBERS <key>` | List all members of a set. |
| `SISMEMBER` | `SISMEMBER <key> <member>` | Check if a value is a member of a set. |
| `HSET` | `HSET <key> <field> <value>` | Set a field/value pair in a hash. |
| `HGET` | `HGET <key> <field>` | Retrieve a single field value from a hash. |
| `HGETALL` | `HGETALL <key>` | Retrieve all fields and values from a hash. |

### Connectivity

| Command | Syntax | Description |
| --- | --- | --- |
| `HELLO` | `HELLO` | Handshake command returning `WORLD`. |
| `PING` | `PING` | Health check command. |

## 4. Client-Side Validation

Before sending a command over TCP, `ElysiumCli` validates:
- Unknown command names (prints `ERR unknown command '<NAME>'. Type HELP for available commands.`).
- Argument count/arity for each command (prints the exact `Usage:` string).
- Integer arguments for `EXPIRE` (`<seconds>`) and `LRANGE` (`<start>`, `<stop>`).
- History shortcut bounds for `!!` and `!n`.