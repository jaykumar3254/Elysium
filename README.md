# Elysium

**A Redis-Inspired In-Memory Key-Value Database Built in Java**

Elysium is an educational in-memory key-value database project built from scratch in Java. Inspired by Redis, Elysium explores the internal mechanics of high-performance databases, focusing on data structures, TCP networking, protocol parsing, memory management, concurrency, persistence, and automated testing.

---

## Current Status: Milestone 1 — Working MVP (Phases 1–4 Completed)

The project has achieved its **Milestone 1 Working MVP (Tasks 1–30)**. Clients can establish TCP connections to the server, execute fundamental database operations (`SET`, `GET`, `EXISTS`, `DEL`, `QUIT`, `HELLO`), receive standardized responses (`OK`, `(nil)`, integers, error messages), and run complete data lifecycles over standard TCP sockets.

### Implemented Features (Milestone 1)

- **In-Memory Storage Engine:**
  - High-performance `DataStore` abstraction backed by `MemoryStore` (`ConcurrentHashMap`).
  - Memory-footprint experimentation and benchmarking suite (`MemoryExperiment`).
- **Command Architecture:**
  - Command parsing and tokenization (`CommandParser`) supporting multi-word string values.
  - Command model (`Command`, `CommandType`) supporting `SET`, `GET`, `DEL`, `EXISTS`, `QUIT`, and `HELLO`.
  - Execution pipeline (`CommandExecutor`) connecting protocol input to storage.
- **Protocol & Response Formatting:**
  - Standardized response formatting (`Response`) matching Redis conventions (`OK`, `(nil)`, integer values, `ERR <message>`).
- **TCP Client-Server Networking:**
  - Robust TCP socket server (`ElysiumServer`) default-listening on port `6379`.
  - Address reuse (`SO_REUSEADDR`) for rapid restarting without port collisions.
  - Graceful disconnection handling (`SocketException` handling, blank-line tolerance, clean `QUIT`/`EXIT` disconnection).
- **Concurrency Model:**
  - Uses a fixed thread pool of 10 worker threads to handle multiple client connections concurrently.
  - Each connected client is handled independently, allowing multiple clients to send commands without waiting for other clients to disconnect.
  - Shared in-memory data is stored using `ConcurrentHashMap`, supporting thread-safe individual storage operations.
  - Individual storage operations are thread-safe, but compound operations involving multiple steps may still require additional synchronization.
- **Client SDK:**
  - Full-featured TCP client (`ElysiumClient` and `LunabaseClient` alias).
  - Built-in end-to-end MVP demonstration flow (`runMvpFlow()`).
- **Testing & Verification:**
  - 73 automated unit and integration tests covering data structures, parsing, executors, protocol formatting, client-server networking, and socket lifecycles.

---

## Planned Roadmap

| Phase | Milestone | Focus Area | Status |
|---|---|---|---|
| Phase 1 | Project Foundation | Maven, Git setup, directory skeleton | Completed |
| Phase 2 | Storage Engine | `DataStore`, `MemoryStore`, memory experiments | Completed |
| Phase 3 | Basic Networking | TCP Sockets, `ElysiumServer`, `ElysiumClient` | Completed |
| Phase 4 | **Milestone 1: Working MVP** | Parser, Executor, `SET`, `GET`, `DEL`, `EXISTS`, Response protocol | **Completed** |
| Phase 5 | Multiple Clients & Concurrency | Multi-threaded client handling, thread pools | In Progress |
| Phase 6 | Numeric Operations | `INCR`, `DECR`, atomic operations | Planned |
| Phase 7 | Complex Data Structures | Lists, Sets, Hashes | Planned |
| Phase 8 | Key Expiration & TTL | Time-to-live, active and passive eviction | Planned |
| Phase 9 | Persistence & Durability | Snapshots (RDB) and Write-Ahead Log (WAL / AOF) | Planned |
| Phase 10 | Eviction & Limits | Max memory limits, LRU eviction policies | Planned |
| Phase 11 | Monitoring & Dashboard | Metrics API, web dashboard | Planned |
| Phase 12 | Benchmarking & Profiling | JMH, latency benchmarks, stress testing | Planned |
| Phase 13 | Containerization & CI/CD | Docker, GitHub Actions pipeline | Planned |

---

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 17+ (Java 26 supported) | Core application and database engine |
| Maven | Dependency management and build lifecycle |
| JUnit 5 | Unit and end-to-end integration testing |
| Git and GitHub | Version control and feature-branch workflows |
| TCP Sockets | Client-server network communication |

---

## Project Structure

```text
Elysium/
├── src/
│   ├── main/java/com/elysium/
│   │   ├── client/          # ElysiumClient & LunabaseClient implementations
│   │   ├── command/         # Command, CommandType, CommandParser, CommandExecutor
│   │   ├── protocol/        # Protocol response formatting (Response)
│   │   ├── server/          # ElysiumServer TCP socket server
│   │   └── storage/         # DataStore, MemoryStore, MemoryExperiment
│   └── test/java/com/elysium/
│       ├── client/          # Client-Server end-to-end TCP integration tests
│       ├── command/         # Command, parser, and executor unit tests
│       ├── protocol/        # Protocol response formatting unit tests
│       ├── server/          # Server socket lifecycle tests
│       └── storage/         # Memory store and storage engine unit tests
├── pom.xml
├── README.md
└── .gitignore
```

---

## How to Run Locally

### Prerequisites

- **Java Development Kit (JDK):** Version 17 or higher (tested with JDK 21 and JDK 26).
- **Maven** (or compile using direct `javac` commands).

---

### Step 1: Build the Project

Using Maven:
```bash
mvn clean compile
```

To run all 73 automated tests:
```bash
mvn test
```

*Note for environments where Maven is not in PATH:*
```powershell
javac -d target/classes (Get-ChildItem -Recurse src/main/java/*.java | % { $_.FullName })
```

---

### Step 2: Start the Elysium Server

Run the server on the default port (`6379`):

**Using Maven:**
```bash
mvn exec:java -Dexec.mainClass="com.elysium.server.ElysiumServer"
```

**Using Java directly:**
```bash
java -cp target/classes com.elysium.server.ElysiumServer
```

**Expected Server Output:**
```text
ElysiumServer started on port 6379
Waiting for a client connection...
```

---

### Step 3: Connect and Interact

You can connect to Elysium using any of the following methods:

#### Option A: Using the Elysium Client (Automated MVP Demo Flow)

In a separate terminal, run:

**Using Maven:**
```bash
mvn exec:java -Dexec.mainClass="com.elysium.client.ElysiumClient"
```

**Using Java directly:**
```bash
java -cp target/classes com.elysium.client.ElysiumClient
```

#### Option B: Using Netcat / Telnet (Interactive Shell)

```bash
nc 127.0.0.1 6379
```
or:
```bash
telnet 127.0.0.1 6379
```

#### Option C: Using PowerShell TCP Connection

```powershell
$client = New-Object System.Net.Sockets.TcpClient("127.0.0.1", 6379)
$stream = $client.GetStream()
$writer = New-Object System.IO.StreamWriter($stream, [System.Text.Encoding]::UTF8)
$reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
$writer.AutoFlush = $true

# Send commands:
$writer.WriteLine("SET user:101 Yash")
$reader.ReadLine()  # Returns: OK

$writer.WriteLine("GET user:101")
$reader.ReadLine()  # Returns: Yash

$writer.WriteLine("QUIT")
$reader.ReadLine()  # Returns: OK
$client.Close()
```

---

## MVP Demonstration Flow

Here is the exact verification sequence executed by `ElysiumClient.runMvpFlow()` demonstrating the completed Milestone 1 capabilities:

```text
Connecting to ElysiumServer at 127.0.0.1:6379...
--- Starting Elysium MVP Flow ---
> SET framework Elysium
< OK
> GET framework
< Elysium
> EXISTS framework
< 1
> DEL framework
< 1
> GET framework
< (nil)
--- MVP Flow Completed Successfully ---
```

### Supported Commands in Milestone 1

| Command | Arguments | Description | Example Response |
|---|---|---|---|
| `SET` | `<key> <value>` | Stores key and string value | `OK` |
| `GET` | `<key>` | Retrieves string value for key | `value` or `(nil)` |
| `EXISTS` | `<key>` | Checks if key exists in storage | `1` (exists) or `0` (does not exist) |
| `DEL` | `<key>` | Deletes key from storage | `1` (deleted) or `0` (not found) |
| `QUIT` / `EXIT` | none | Closes connection cleanly | `OK` |
| `HELLO` | none | Simple handshake ping | `WORLD` |

---

## License

See the `LICENSE` file in this repository.
