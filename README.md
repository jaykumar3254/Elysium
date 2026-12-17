# Elysium

**A Redis-Inspired In-Memory Key-Value Database Built in Java**

Elysium is an educational in-memory database built from scratch using Java 17. Inspired by Redis, it explores database internals, data structures, TCP networking, command processing, concurrency, persistence, and automated testing.

---

## Current Status

**Milestone 1: Working MVP — Completed**

**Phases 1–7: Completed**

Elysium currently supports TCP client-server communication, concurrent clients, atomic numeric operations, and four in-memory data types:

- Strings
- Lists
- Sets
- Hashes

The storage engine uses a `ConcurrentHashMap` with a common `Value` abstraction to manage different data types.

## Implemented Features

### 1. In-Memory Storage Engine
- `DataStore` interface and `MemoryStore` implementation.
- Concurrent key-value storage.
- Typed value abstraction using `Value`.
- String, List, Set, and Hash implementations.
- Atomic numeric operations using `INCR` and `DECR`.
- Wrong-type operation detection.

### 2. Command Architecture
- `Command`, `CommandType`, and `CommandParser`.
- Command execution through `CommandExecutor`.
- Argument validation and error responses.
- Support for multi-word values in `SET`.

### 3. Data Structures

| Type | Implementation | Supported Operations |
|---|---|---|
| String | `StringValue` | SET, GET |
| List | `ListValue` | LPUSH, RPUSH, LPOP, RPOP, LRANGE, LLEN |
| Set | `SetValue` | SADD, SREM, SISMEMBER, SMEMBERS |
| Hash | `HashValue` | HSET, HGET, HDEL, HGETALL |

### 4. Networking
- TCP socket server (`ElysiumServer`).
- TCP client (`ElysiumClient`).
- Multiple concurrent client connections.
- Graceful client disconnection.
- Support for HELLO, QUIT, and EXIT.

### 5. Concurrency
- ConcurrentHashMap-backed storage.
- Fixed thread pool for client handling.
- Atomic per-key collection mutations.
- Synchronized collection operations.
- Concurrent numeric-operation tests.

### 6. Testing
- JUnit 5 unit and integration tests.
- Command parsing and execution tests.
- Storage and data structure tests.
- Client-server integration tests.
- Concurrent operation tests.

### 7. Snapshot Persistence
- Versioned binary snapshot format.
- Serialization and restoration of strings, lists, sets, and hashes.
- TTL and LRU ordering preservation.
- CRC32 checksum validation.
- Temporary-file writing and atomic replacement when supported.
- Snapshot restoration before accepting client connections.
- Configurable snapshot file path.
- Explicit snapshot saving through `saveSnapshot()`.

**Latest verified result: 298 tests passed, 0 failures, 0 errors.**

---

## Supported Commands

### String and Key Commands

| Command | Syntax | Description |
|---|---|---|
| SET | `SET key value` | Store a string |
| GET | `GET key` | Retrieve a string |
| DEL | `DEL key` | Delete a key |
| EXISTS | `EXISTS key` | Check key existence |
| INCR | `INCR key` | Increment numeric value |
| DECR | `DECR key` | Decrement numeric value |

### List Commands

| Command | Syntax | Description |
|---|---|---|
| LPUSH | `LPUSH key value [value ...]` | Insert elements at the beginning |
| RPUSH | `RPUSH key value [value ...]` | Insert elements at the end |
| LPOP | `LPOP key` | Remove the first element |
| RPOP | `RPOP key` | Remove the last element |
| LRANGE | `LRANGE key start stop` | Retrieve a range of elements |
| LLEN | `LLEN key` | Return list length |

### Set Commands

| Command | Syntax | Description |
|---|---|---|
| SADD | `SADD key member [member ...]` | Add unique members |
| SREM | `SREM key member [member ...]` | Remove members |
| SISMEMBER | `SISMEMBER key member` | Check membership |
| SMEMBERS | `SMEMBERS key` | Retrieve all members |

### Hash Commands

| Command | Syntax | Description |
|---|---|---|
| HSET | `HSET key field value` | Insert or update a field |
| HGET | `HGET key field` | Retrieve a field |
| HDEL | `HDEL key field` | Delete a field |
| HGETALL | `HGETALL key` | Retrieve all fields and values |

### Connection Commands

| Command | Description |
|---|---|
| HELLO | Perform a simple handshake |
| QUIT | Close the client connection |
| EXIT | Close the client connection |

---

## Example Usage

```text
SET name Elysium
OK

GET name
Elysium

INCR counter
1

RPUSH languages Java Python C++
3

LRANGE languages 0 -1
Java Python C++

SADD technologies Java Redis
2

SISMEMBER technologies Java
1

HSET user:1 name Jay
1

HGET user:1 name
Jay

HGETALL user:1
name Jay

DEL name
1
```

Responses use the project's simple text protocol, including `OK`, `(nil)`, integer values, and `ERR` messages.

---

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Core database implementation |
| Maven | Build and dependency management |
| JUnit 5 | Unit and integration testing |
| ConcurrentHashMap | Concurrent storage |
| TCP Sockets | Client-server communication |
| Git and GitHub | Version control |

---

## Project Structure

```text
Elysium/
├── src/
│   ├── main/
│   │   └── java/com/elysium/
│   │       ├── client/
│   │       ├── command/
│   │       ├── model/
│   │       ├── protocol/
│   │       ├── server/
│   │       └── storage/
│   └── test/
│       └── java/com/elysium/
│           ├── client/
│           ├── command/
│           ├── model/
│           ├── protocol/
│           └── storage/
├── pom.xml
├── README.md
└── .gitignore
```

---

## How to Run Locally

### Prerequisites

- JDK 17 or higher.
- Apache Maven.
- Git.

### 1. Clone the Repository

```bash
git clone <your-repository-url>
cd Elysium
```

### 2. Build the Project

```bash
mvn clean compile
```

### 3. Run Tests

```bash
mvn clean test
```

### 4. Start the Server

```bash
mvn exec:java -Dexec.mainClass="com.elysium.server.ElysiumServer"
```

The default server port is `6379`.

### 5. Connect to the Server

Using Netcat:

```bash
nc 127.0.0.1 6379
```

Or using Telnet:

```bash
telnet 127.0.0.1 6379
```

---

## Roadmap

| Phase | Focus Area | Status |
|---|---|---|
| Phase 1 | Project Foundation | Completed |
| Phase 2 | Storage Engine | Completed |
| Phase 3 | Basic Networking | Completed |
| Phase 4 | Working MVP | Completed |
| Phase 5 | Multiple Clients & Concurrency | Completed |
| Phase 6 | Numeric Operations | Completed |
| Phase 7 | Complex Data Structures | Completed |
| Phase 8 | Key Expiration & TTL | Completed |
| Phase 9 | Persistence & Durability | Completed |
| Phase 10 | Eviction & Memory Limits | Completed |
| Phase 11 | Monitoring & Dashboard | Completed |
| Phase 12 | Snapshot Persistence | Completed |
| Phase 13 | Containerization & CI/CD | Planned |

---

## Future Development

Planned improvements include:

- Key expiration and TTL management.
- Snapshot persistence (RDB).
- Append-only file persistence (AOF).
- Memory limits and eviction policies.
- Monitoring and metrics dashboard.
- Performance benchmarking and profiling.
- Docker and CI/CD integration.

---

## License

See the `LICENSE` file in this repository.