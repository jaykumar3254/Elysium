# Elysium — System Architecture

## 1. Overview

Elysium is a Redis-inspired, in-memory key-value database implemented in Java. Its architecture separates client communication, command processing, data storage, and supporting infrastructure into distinct components.

The system will be developed incrementally, starting with basic key-value operations and later expanding to support networking, concurrency, additional data types, persistence, and monitoring.

## 2. Architectural Goals

- Maintain a modular and maintainable codebase.
- Separate network communication from command execution and storage.
- Make individual components easier to test.
- Support future extensions without unnecessary coupling.
- Provide a foundation for concurrent clients and persistence.

## 3. High-Level Architecture

```text
+----------------------+
|     Client / CLI     |
+----------------------+
           |
           | TCP requests
           v
+----------------------+
|      TCP Server      |
+----------------------+
           |
           v
+----------------------+
|  Command Processing  |
| Parser + Executor    |
+----------------------+
           |
           v
+----------------------+
|    Storage Engine    |
| DataStore / Memory   |
+----------------------+
           |
           v
+----------------------+
|  In-Memory Key-Value |
|       Data           |
+----------------------+

Future supporting components:
Persistence | Metrics | Monitoring API
```

## 4. Core Components

### 4.1 Client and CLI

The client sends database commands and displays server responses. The planned CLI will provide an interactive interface for executing commands.

**Package:** `com.elysium.cli`

### 4.2 TCP Server

The server will accept client connections and receive requests over TCP. Connection handling and concurrent client support will be added in later development phases.

**Package:** `com.elysium.server`

### 4.3 Command Processing

The command layer will execute operations such as `SET`, `GET`, `DEL`, and `EXISTS`. It will coordinate command execution and interact with the storage engine.

**Package:** `com.elysium.command`

### 4.4 Protocol

The protocol layer will parse incoming command text, validate command syntax, and format responses consistently.

**Package:** `com.elysium.protocol`

### 4.5 Storage Engine

The storage engine will provide the core interface for setting, retrieving, deleting, and checking keys. The initial implementation is planned to use Java's `HashMap`.

**Package:** `com.elysium.storage`

### 4.6 Data Models

The model layer will represent stored values. The planned data types include strings, lists, sets, and hashes.

**Package:** `com.elysium.model`

### 4.7 Persistence

The persistence layer provides versioned binary snapshots of the in-memory database.

`SnapshotManager` handles serialization, checksum validation, and file replacement. `SnapshotData` represents an independent snapshot of database entries and LRU metadata.

`ElysiumServer` restores an existing snapshot during startup before accepting client connections.

Snapshot saving is currently explicit through `saveSnapshot()`. Automatic shutdown persistence and WAL recovery are future improvements.

**Package:** `com.elysium.persistence`

### 4.8 Metrics

The metrics layer will track statistics such as key count, command counts, active connections, and approximate memory usage.

**Package:** `com.elysium.metrics`

### 4.9 Monitoring

The monitoring layer will expose runtime information to a future dashboard through an API.

**Package:** `com.elysium.monitor`

## 5. Request Processing Flow

The planned request lifecycle is:

1. A client sends a command.
2. The TCP server receives the request.
3. The protocol layer parses and validates the command.
4. The command layer executes the requested operation.
5. The storage engine reads or modifies the in-memory data.
6. The server returns a response to the client.

## 6. Initial Command Set

| Command | Purpose |
|---|---|
| `SET key value` | Store a value |
| `GET key` | Retrieve a value |
| `DEL key` | Delete a key |
| `EXISTS key` | Check whether a key exists |

These commands describe the initial planned interface; their implementation will be completed in subsequent tasks.

## 7. Technology Stack

- **Java:** Core application language.
- **Maven:** Build and dependency management.
- **JUnit 5:** Automated testing.
- **TCP Sockets:** Planned client-server communication.
- **Git and GitHub:** Version control and collaboration.
- **GitHub Actions:** Automated build and test workflow.

Additional technologies for monitoring, benchmarking, and deployment will be introduced when those phases begin.

## 8. Testing Strategy

The project will use multiple testing levels:

- **Unit tests:** Verify individual components and methods.
- **Integration tests:** Verify interactions between command processing and storage.
- **End-to-end tests:** Verify the complete client-to-server request flow.
- **Concurrency tests:** Verify behavior under simultaneous client operations.
- **Performance tests:** Measure throughput, latency, and resource usage.

## 9. Planned Evolution

The architecture will evolve through the following stages:

1. Project foundation and storage interface.
2. In-memory key-value storage.
3. TCP server and client communication.
4. Command parsing and execution.
5. Concurrent client support.
6. Additional data types and expiration.
7. Metrics, monitoring, and memory management.
8. Persistence and recovery.
9. Benchmarking, containerization, and deployment.

## 10. Current Implementation Status

The project currently has a Maven-based Java structure and Phase-12 is completed. The components described above represent the intended architecture; features will be marked as implemented only after their code and tests are completed.

This document will be updated as the architecture evolves.

## 11. Race Condition Analysis

The `DEL` command in `CommandExecutor` checks whether a key exists and then deletes it using two separate operations. When multiple clients access the same key concurrently, another operation may modify or delete the key between these steps.

- **Potential issue:** The response returned by `DEL` may not accurately reflect the key's state when the deletion occurs.
- **Reason:** Although `ConcurrentHashMap` makes individual storage operations thread-safe, it does not make the combined `exists()` and `delete()` sequence atomic.
- **Possible improvement:** Introduce an atomic delete operation in the `DataStore` interface that removes the key and reports whether it existed as a single operation.
