# Elysium

**A Redis-Inspired In-Memory Key-Value Database Built in Java**

Elysium is an in-memory database built from scratch using Java 17, paired with a real-time React monitoring dashboard. Inspired by Redis, it explores database internals, data structures, TCP networking, command processing, concurrency, TTL expiration, LRU eviction, WAL & snapshot persistence, authentication, CI/CD, Docker containerization, and cloud deployment.

---

## Live Deployment

Elysium is deployed and running live on **Railway**:

| Service | URL / Address | Purpose |
|---|---|---|
| **React Monitoring Dashboard** | `https://thorough-mindfulness-production-1d460653.up.railway.app` | Live metrics, memory utilization & key explorer |
| **Monitoring REST API** | `https://elysium-production-ca6b4aa5.up.railway.app/monitor/info` | HTTP JSON endpoints (`/monitor/info`, `/monitor/keys`) |
| **TCP Server (CLI Proxy)** | `centerbeam.proxy.rlwy.net:49052` | Raw TCP socket endpoint forwarded to container port `6379` |

### Connect to the Live Server via CLI

```powershell
java -cp target/classes com.elysium.cli.ElysiumCli centerbeam.proxy.rlwy.net 49052
```

When `ELYSIUM_PASSWORD` is configured on the server, authenticate first inside the CLI:

```text
elysium> AUTH <your-password>
OK
```

---

## Architecture Overview

```text
ElysiumCli / TCP Client ──(TCP :6379)──▶ ElysiumServer (Java 17)
                                              │  (AUTH & Size Limits)
                                    ┌─────────┴─────────┐
                                    ▼                   ▼
                              MemoryStore        WAL / Snapshots
                    (String, List, Set, Hash,       (/app/data)
                       TTL & LRU Eviction)
                                    │
                                    ▼
                        MonitoringServer (HTTP :8080)
                         /monitor/info  |  /monitor/keys
                                    │
                                    ▼
                       elysium-dashboard (React + Vite)
```

---

## Current Status

**v1.0.0 — All 19 Phases Completed & Verified in Production**

- **Tests:** 298 passed, 0 failures, 0 errors
- **CI/CD:** GitHub Actions automatically builds, tests (`mvn -B clean test`), and verifies the Docker image on every push and pull request
- **Security:** Optional `AUTH <password>` via `ELYSIUM_PASSWORD` environment variable + 64 KB maximum command length enforcement
- **Cloud:** Deployed on Railway with persistent volume storage verified across restarts

---

## Implemented Features

### 1. In-Memory Storage Engine
- `DataStore` interface and `MemoryStore` implementation backed by `ConcurrentHashMap`.
- Typed value abstraction using `Value` (String, List, Set, Hash).
- Atomic numeric operations using `INCR` and `DECR`.
- Wrong-type operation detection and consistent error responses.

### 2. Command Architecture & CLI
- `Command`, `CommandType`, `CommandParser`, and `CommandExecutor`.
- Argument validation and structured error responses (`OK`, `(nil)`, integers, `ERR`).
- Support for multi-word values in `SET`.
- Interactive CLI client (`ElysiumCli`) with command validation and `AUTH`, `PING`, `HELLO`, `HELP`, `QUIT`, and `EXIT`.

### 3. Data Structures

| Type | Implementation | Supported Operations |
|---|---|---|
| String | `StringValue` | SET, GET |
| List | `ListValue` | LPUSH, RPUSH, LPOP, RPOP, LRANGE, LLEN |
| Set | `SetValue` | SADD, SREM, SISMEMBER, SMEMBERS |
| Hash | `HashValue` | HSET, HGET, HDEL, HGETALL |

### 4. Networking, Concurrency & Security
- Multi-threaded TCP socket server (`ElysiumServer`) on port `6379`.
- Atomic per-key collection mutations and synchronized collection operations.
- Optional per-connection `AUTH <password>` authentication controlled by `ELYSIUM_PASSWORD`.
- Maximum command length guard (`64 KB`) to reject oversized payloads safely.

### 5. TTL Expiration & LRU Eviction
- Key expiration with lazy expiration on access and background active-expiration worker.
- Configurable memory limit (`maxMemory`) with memory-pressure detection.
- `LRUEvictionPolicy` tracking key access order and evicted key counts.

### 6. Persistence & Durability
- Write-Ahead Log (WAL) recording and crash/restart replay recovery.
- Versioned binary snapshot format with CRC32 checksum validation.
- Preserves strings, lists, sets, hashes, TTL, and LRU ordering.
- Atomic temporary-file replacement and automatic restoration on startup.
- Verified persistence across live Railway container restarts using mounted volumes (`/app/data`).

### 7. Monitoring & React Dashboard
- Built-in HTTP monitoring server (`MonitoringServer`) on port `8080`.
- REST endpoints (`/monitor/info`, `/monitor/keys`) with CORS support.
- React + TypeScript + Vite dashboard (`elysium-dashboard`) displaying Total Keys, Evicted Keys, Memory Usage, Active Connections, Memory Utilization, and live Key Explorer.

### 8. Containerization, CI/CD & Cloud
- Multi-stage `Dockerfile` (Maven + Eclipse Temurin 17).
- `docker-compose.yml` for local multi-service orchestration with persistent volumes.
- GitHub Actions workflow (`.github/workflows/ci.yml`) for automated JUnit testing and Docker build verification.
- Deployed live on Railway with persistent volume storage, HTTP monitoring domain, and TCP proxy.

---

## Supported Commands

### String, Key & Expiration Commands

| Command | Syntax | Description |
|---|---|---|
| SET | `SET key value [EX seconds]` | Store a string (optional TTL) |
| GET | `GET key` | Retrieve a string |
| DEL | `DEL key` | Delete a key |
| EXISTS | `EXISTS key` | Check key existence |
| EXPIRE | `EXPIRE key seconds` | Set key expiration time |
| TTL | `TTL key` | Get remaining time-to-live |
| INCR | `INCR key` | Atomically increment numeric value |
| DECR | `DECR key` | Atomically decrement numeric value |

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

### Connection & Security Commands

| Command | Syntax | Description |
|---|---|---|
| AUTH | `AUTH <password>` | Authenticate connection when `ELYSIUM_PASSWORD` is set |
| HELLO | `HELLO` | Perform a simple handshake (`WORLD`) |
| PING | `PING` | Check server connectivity |
| INFO | `INFO` | Display server metrics and info |
| HELP | `HELP` | Display available commands in CLI |
| QUIT / EXIT | `QUIT` / `EXIT` | Close the client connection |

---

## Example Usage

```text
elysium> AUTH <your-password>
OK

elysium> SET name Elysium
OK

elysium> GET name
Elysium

elysium> INCR counter
1

elysium> RPUSH languages Java Python C++
3

elysium> LRANGE languages 0 -1
Java Python C++

elysium> SADD technologies Java Redis
2

elysium> SISMEMBER technologies Java
1

elysium> HSET user:1 name Jay
1

elysium> HGETALL user:1
name Jay

elysium> DEL name
1
```

---

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Core database server, benchmark suite, and CLI |
| Maven | Build and dependency management |
| JUnit 5 | Unit and integration testing (298 tests) |
| ConcurrentHashMap | Thread-safe in-memory storage |
| TCP Sockets | Client-server protocol (`:6379`) |
| HTTP Server (`HttpExchange`) | Monitoring REST API (`:8080`) |
| React, TypeScript & Vite | Live monitoring dashboard (`elysium-dashboard`) |
| Docker & Docker Compose | Containerization and local orchestration |
| GitHub Actions | Automated CI testing and Docker build checks |
| Railway | Cloud hosting, TCP proxy, and persistent volumes |

---

## Project Structure

```text
Elysium/
├── .github/
│   └── workflows/
│       └── ci.yml
├── docs/
│   ├── DOCKER.md
│   ├── DURABILITY_AND_RECOVERY.md
│   ├── memory.md
│   ├── MONITORING.md
│   ├── SNAPSHOT_PERSISTENCE.md
│   └── WAL_DESIGN.md
├── elysium-dashboard/
│   └── src/
│       ├── components/
│       ├── services/
│       └── types/
├── src/
│   ├── main/
│   │   └── java/com/elysium/
│   │       ├── benchmark/
│   │       ├── cli/
│   │       ├── client/
│   │       ├── command/
│   │       ├── config/
│   │       ├── metrics/
│   │       ├── model/
│   │       ├── monitor/
│   │       ├── persistence/
│   │       ├── protocol/
│   │       ├── server/
│   │       ├── storage/
│   │       └── ElysiumApp.java
│   └── test/
│       └── java/com/elysium/
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── README.md
└── .gitignore
```

---

## How to Run Locally

### Option A: Docker Compose

```bash
docker compose up --build
```

- TCP Server runs on `localhost:6379`
- Monitoring API runs on `http://localhost:8080`

### Option B: Manual Setup with Maven

#### 1. Clone, Compile & Test
```bash
git clone <your-repository-url>
cd Elysium
mvn clean test
```

#### 2. Start the Backend Server
```bash
mvn exec:java -Dexec.mainClass="com.elysium.server.ElysiumServer"
```

*(Optional: set `ELYSIUM_PASSWORD` in your environment to require `AUTH <password>` for TCP clients.)*

#### 3. Connect with `ElysiumCli`
```bash
java -cp target/classes com.elysium.cli.ElysiumCli 127.0.0.1 6379
```

#### 4. Start the React Monitoring Dashboard
```bash
cd elysium-dashboard
npm install
npm run dev
```

Open `http://localhost:5173`. Set `VITE_MONITOR_API_URL` in `elysium-dashboard/.env` to point to a custom backend URL.

---

## Complete 19-Phase Roadmap

| Phase | Focus Area | Status |
|---|---|---|
| Phase 1 | Foundation | Completed |
| Phase 2 | Understand Java Memory | Completed |
| Phase 3 | First TCP Database | Completed |
| Phase 4 | Command Protocol | Completed |
| Phase 5 | Multiple Clients & Concurrency | Completed |
| Phase 6 | Numeric Operations | Completed |
| Phase 7 | Data Types (String, List, Set, Hash) | Completed |
| Phase 8 | TTL & Expiration | Completed |
| Phase 9 | Memory Metrics | Completed |
| Phase 10 | Live Current-Memory Monitor | Completed |
| Phase 11 | Memory Limit & LRU Eviction | Completed |
| Phase 12 | Snapshot Persistence | Completed |
| Phase 13 | Write-Ahead Log & Recovery | Completed |
| Phase 14 | Interactive CLI | Completed |
| Phase 15 | Stress Testing & Benchmarking | Completed |
| Phase 16 | Docker & Docker Compose | Completed |
| Phase 17 | Cloud Deployment (Railway) | Completed |
| Phase 18 | CI/CD & Security (`AUTH`, Size Limits, Actions) | Completed |
| Phase 19 | Final Documentation & Release (`v1.0.0`) | Completed |

---

## License

See the `LICENSE` file in this repository.