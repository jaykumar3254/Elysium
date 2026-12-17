# Elysium

**A Redis-Inspired In-Memory Key-Value Database Built in Java**

Elysium is an educational, Redis-inspired in-memory key-value database built from scratch in Java 17 by a 3-member sequential relay team. It covers TCP networking, multiple data structures, TTL expiration, concurrency, memory metrics, LRU eviction, Snapshot & WAL persistence, a live React monitoring dashboard, benchmarking, Docker containerization, and cloud deployment on Railway.

---

## Live Deployment (Railway)

| Service | URL / Address | Purpose |
|---|---|---|
| **React Monitoring Dashboard** | `https://thorough-mindfulness-production-1d460653.up.railway.app` | Live metrics, memory status & key explorer |
| **Monitoring REST API** | `https://elysium-production-ca6b4aa5.up.railway.app/monitor/info` | HTTP JSON endpoints (`/monitor/info`, `/monitor/keys`) |
| **TCP Server (CLI Proxy)** | `centerbeam.proxy.rlwy.net:49052` | Raw TCP socket endpoint forwarded to container port `6379` |

### Connect to the Live Server via CLI

```powershell
java -cp target/classes com.elysium.cli.ElysiumCli centerbeam.proxy.rlwy.net 49052
```

---

## System Architecture

```text
ElysiumCli / TCP Client
          │ TCP (:6379)
          ▼
     ElysiumServer
          │
          ▼
Command Parser ──▶ Command Executor
          │
          ▼
Memory Engine: String / List / Set / Hash / TTL / LRU Eviction
          │
    ┌─────┴─────┐
    ▼           ▼
Snapshot + WAL  Metrics
 (/app/data)       │
                   ▼
          Monitoring API (:8080) ──▶ Live React Dashboard (Vite)
                   │
                   ▼
          Docker & Docker Compose ──▶ Cloud Deployment (Railway)
```

---

## Phase Progress & Roadmap

Elysium follows a **19-Phase Sequential Relay Execution Plan** across an 8-week schedule:

| Phase | Focus Area | Status |
|---|---|---|
| **Phase 1** | Foundation (Repo, Maven, Package Skeleton, README, Docs, CI) | Completed |
| **Phase 2** | Understand Java Memory (Heap/Stack, `DataStore`, `MemoryStore`) | Completed |
| **Phase 3** | First TCP Database (`ElysiumServer`, `ElysiumClient`, `HELLO`) | Completed |
| **Phase 4** | Command Protocol (`SET`, `GET`, `DEL`, `EXISTS`, Parser, E2E Tests) | Completed |
| **Milestone 1** | Working MVP (`SET → GET → EXISTS → DEL → GET`) | Completed |
| **Phase 5** | Multiple Clients & Concurrency (`ConcurrentHashMap`, Thread Pool) | Completed |
| **Phase 6** | Numeric Operations (Atomic `INCR`, `DECR`, Concurrency Tests) | Completed |
| **Phase 7** | Data Types (`StringValue`, `ListValue`, `SetValue`, `HashValue`) | Completed |
| **Phase 8** | TTL & Expiration (`EXPIRE`, `TTL`, Lazy & Active Expiration) | Completed |
| **Phase 9** | Memory Metrics (`MemoryMetrics`, Command Counters, `INFO`) | Completed |
| **Phase 10** | Live Current-Memory Monitor (`MonitoringServer` + React Dashboard) | Completed |
| **Phase 11** | Memory Limit & LRU Eviction (`maxMemory`, `LRUEvictionPolicy`) | Completed |
| **Phase 12** | Snapshot Persistence (`SnapshotManager`, CRC32 Checksum, Recovery) | Completed |
| **Phase 13** | Write-Ahead Log & Recovery (`WALManager`, Replay, Crash Recovery) | Completed |
| **Phase 14** | Interactive CLI (`ElysiumCli`, `HELP`, `INFO`, `QUIT`, `EXIT`) | Completed |
| **Phase 15** | Stress Testing & Benchmarking (`benchmark` package, Throughput/Latency) | Completed |
| **Phase 16** | Docker (`Dockerfile`, `docker-compose.yml`, Persistent Volumes) | Completed |
| **Phase 17** | Cloud Deployment (Railway Backend, Dashboard, TCP Proxy, Volume) | Completed |
| **Phase 18** | CI/CD & Security (PR Checks, `AUTH`, Size/Connection Limits, Timeouts) | In Progress / Planned |
| **Phase 19** | Final Documentation & Release (Reports, Checklist, Tag, Final Demo) | Planned |

---

## Implemented Features (Phases 1–17)

- **In-Memory Storage Engine:** `DataStore` interface backed by `MemoryStore` using `ConcurrentHashMap` and typed `Value` abstractions (`StringValue`, `ListValue`, `SetValue`, `HashValue`).
- **Command Protocol & Execution:** `CommandParser` and `CommandExecutor` supporting validation, multi-word `SET` values, wrong-type detection, and consistent responses (`OK`, `(nil)`, integers, `ERR`).
- **Concurrency:** Thread-pool socket server supporting multiple concurrent clients, atomic `INCR`/`DECR`, and synchronized collection mutations.
- **TTL & Expiration:** Key expiration with `EXPIRE`/`TTL`, lazy expiration on access, and background active-expiration worker.
- **Memory Limits & LRU Eviction:** Configurable `maxMemory`, pressure detection, `LRUEvictionPolicy`, and evicted-key tracking.
- **Persistence & Durability:** Versioned binary snapshot persistence (`SnapshotManager` with CRC32 checksum validation) and Write-Ahead Log (`WALManager`) replay verified across live Railway container restarts.
- **Live Monitoring & Dashboard:** Built-in HTTP `MonitoringServer` on port `8080` exposing `/monitor/info` and `/monitor/keys` with CORS support, paired with the `elysium-dashboard` React + TypeScript + Vite web app.
- **Interactive CLI:** `ElysiumCli` supporting command history, `PING`, `HELLO`, `HELP`, `INFO`, `QUIT`, and `EXIT`.
- **Testing & Benchmarking:** JUnit 5 unit/integration/concurrency test suite (**298 tests passed, 0 failures, 0 errors**) plus a dedicated `benchmark` package.
- **Containerization & Cloud:** Multi-stage `Dockerfile`, `docker-compose.yml`, and live Railway deployment with persistent storage at `/app/data`.

---

## Supported Commands

### String & Key Commands
| Command | Syntax | Description |
|---|---|---|
| `SET` | `SET key value` | Store a string value |
| `GET` | `GET key` | Retrieve a string value |
| `DEL` | `DEL key` | Delete a key |
| `EXISTS` | `EXISTS key` | Check key existence |
| `INCR` | `INCR key` | Atomically increment a numeric value |
| `DECR` | `DECR key` | Atomically decrement a numeric value |
| `EXPIRE` | `EXPIRE key seconds` | Set a key's time-to-live |
| `TTL` | `TTL key` | Get remaining time-to-live |

### List Commands
| Command | Syntax | Description |
|---|---|---|
| `LPUSH` | `LPUSH key value [value ...]` | Prepend elements to a list |
| `RPUSH` | `RPUSH key value [value ...]` | Append elements to a list |
| `LPOP` | `LPOP key` | Remove and return the first element |
| `RPOP` | `RPOP key` | Remove and return the last element |
| `LRANGE` | `LRANGE key start stop` | Retrieve a range of elements |
| `LLEN` | `LLEN key` | Return list length |

### Set Commands
| Command | Syntax | Description |
|---|---|---|
| `SADD` | `SADD key member [member ...]` | Add unique members |
| `SREM` | `SREM key member [member ...]` | Remove members |
| `SISMEMBER` | `SISMEMBER key member` | Check membership |
| `SMEMBERS` | `SMEMBERS key` | Retrieve all members |

### Hash Commands
| Command | Syntax | Description |
|---|---|---|
| `HSET` | `HSET key field value` | Insert or update a hash field |
| `HGET` | `HGET key field` | Retrieve a hash field |
| `HDEL` | `HDEL key field` | Delete a hash field |
| `HGETALL` | `HGETALL key` | Retrieve all fields and values |

### Connection & Server Commands
| Command | Description |
|---|---|
| `HELLO` | Perform a simple handshake |
| `PING` | Verify server connectivity |
| `INFO` | Display server metrics and memory statistics |
| `HELP` | Display available CLI commands |
| `QUIT` / `EXIT` | Close the client connection |

---

## Project Structure

```text
Elysium/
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
│   ├── main/java/com/elysium/
│   │   ├── benchmark/
│   │   ├── cli/
│   │   ├── client/
│   │   ├── command/
│   │   ├── config/
│   │   ├── metrics/
│   │   ├── model/
│   │   ├── monitor/
│   │   ├── persistence/
│   │   ├── protocol/
│   │   ├── server/
│   │   ├── storage/
│   │   └── ElysiumApp.java
│   └── test/java/com/elysium/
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
- TCP Server: `localhost:6379`
- Monitoring API: `http://localhost:8080`

### Option B: Manual Setup (Maven + Vite)
```bash
# 1. Build and test
mvn clean test

# 2. Start backend server
mvn exec:java -Dexec.mainClass="com.elysium.server.ElysiumServer"

# 3. Connect interactive CLI
java -cp target/classes com.elysium.cli.ElysiumCli 127.0.0.1 6379

# 4. Start React monitoring dashboard
cd elysium-dashboard
npm install
npm run dev
```
Open `http://localhost:5173`. Set `VITE_MONITOR_API_URL` in `elysium-dashboard/.env` to point the dashboard at a custom backend URL.

---

## Team Workflow (Relay Model)

There are no permanent subsystem owners. Work rotates sequentially (`M1 → M2 → M3 → M1`):
1. Pull the latest `develop` branch and review the previous task.
2. Create a feature branch, implement the task, and ensure everything compiles and passes tests.
3. Commit with clear prefixes (`feat:`, `fix:`, `test:`, `docs:`, `refactor:`, `perf:`, `build:`).
4. Open a Pull Request and merge into `develop` after review.

---

## Next Up (Phases 18–19)

- **Phase 18 (CI/CD & Security):** Automated PR tests, Docker image CI, `AUTH` authentication for remote TCP access, max command/value sizes, connection limits, and request timeouts.
- **Phase 19 (Final Documentation & Release):** Finalize all design docs, publish real benchmark results, run the final test checklist, create a release tag, and rehearse the end-to-end demo sequence.

---

## License

See the `LICENSE` file in this repository.