
# Elysium Monitoring System

## 1. Overview

Elysium includes a monitoring system that exposes runtime database statistics through an HTTP API and displays them using a React-based dashboard.

The monitoring system provides visibility into:

- Total number of stored keys.
- Estimated memory consumption.
- Configured maximum memory threshold.
- Memory utilization percentage.
- Active client connections.
- Command execution statistics.
- Stored keys, values, data types, and TTL.
- Distribution of keys across supported data structures.

The monitoring system is designed to observe database activity without interfering with normal database operations.

## 2. Architecture

The monitoring system consists of three major components:

1. Elysium TCP database server.
2. Java Monitoring HTTP API.
3. React monitoring dashboard.

### High-Level Architecture

```text
             Database Client
                    |
                    | TCP :6379
                    v
          +---------------------+
          |    Elysium Server   |
          +---------------------+
                    |
                    v
          +---------------------+
          |   CommandExecutor  |
          +---------------------+
                    |
                    v
          +---------------------+
          |     MemoryStore    |
          +---------------------+
                    |
          +---------+----------+
          |                    |
          v                    v
   Database Operations    Memory Metrics
                               |
                               v
                    +----------------------+
                    |   MonitoringServer   |
                    |      HTTP API        |
                    +----------------------+
                               |
                     HTTP :8080
                               |
                               v
                    +----------------------+
                    |   React Dashboard    |
                    |                      |
                    |  Metrics             |
                    |  Command Charts      |
                    |  Memory Utilization  |
                    |  Key Explorer        |
                    |  Type Distribution   |
                    +----------------------+
```

## 3. Backend Components

### 3.1 MonitoringServer

**Package:** `com.elysium.monitor`

`MonitoringServer` provides HTTP endpoints for accessing database monitoring information.

Responsibilities:

- Start and stop the monitoring HTTP server.
- Handle monitoring requests.
- Collect statistics from CommandExecutor and MemoryStore.
- Serialize key information into JSON.
- Configure CORS for the React dashboard.
- Return appropriate HTTP responses.

The monitoring server uses Java's built-in `HttpServer`.

### 3.2 MemoryStore

**Package:** `com.elysium.storage`

MemoryStore is the primary in-memory storage engine.

It uses a ConcurrentHashMap to store keys and their corresponding entries.

Supported data structures:

| Type | Implementation |
|---|---|
| STRING | StringValue |
| LIST | ListValue |
| SET | SetValue |
| HASH | HashValue |

MemoryStore provides monitoring methods:

- `getTotalKeyCount()`
- `getEstimatedMemoryUsageBytes()`
- `getKeySnapshot()`
- `ttl(key)`

The key snapshot provides a read-only representation of currently stored keys.

Expired entries are excluded through the existing lazy expiration mechanism.

### 3.3 CommandExecutor

**Package:** `com.elysium.command`

CommandExecutor connects command execution with the storage engine and exposes command metrics.

The monitoring system uses its metrics to report:

- GET count
- SET count
- DEL count
- INCR count
- DECR count
- EXPIRE count

## 4. Monitoring API

The monitoring HTTP API runs on port `8080`.

### 4.1 Database Information

**Endpoint:**

`GET /monitor/info`

Returns database-level statistics.

Example response:

```json
{
  "keys": 5,
  "used_memory_bytes": 118,
  "max_memory_bytes": 536870912,
  "memory_usage_percent": 0.00,
  "active_connections": 0,
  "commands": {
    "get": 3,
    "set": 3,
    "del": 0,
    "incr": 0,
    "decr": 0,
    "expire": 1
  }
}
```

Response fields:

| Field | Description |
|---|---|
| keys | Number of active stored keys |
| used_memory_bytes | Estimated storage memory usage |
| max_memory_bytes | Configured monitoring threshold |
| memory_usage_percent | Estimated usage as a percentage |
| active_connections | Active database connections |
| commands | Command execution counters |

### 4.2 Key Information

**Endpoint:**

`GET /monitor/keys`

Returns a snapshot of stored keys.

Example response:

```json
{
  "keys": [
    {
      "key": "username",
      "type": "STRING",
      "value": "Jaykumar",
      "ttl": -1
    },
    {
      "key": "verify_list",
      "type": "LIST",
      "value": ["Java", "Spring", "React"],
      "ttl": -1
    }
  ]
}
```

Key response fields:

| Field | Description |
|---|---|
| key | Stored key name |
| type | Data structure type |
| value | Stored value |
| ttl | Remaining time to live in seconds |

TTL conventions:

- `-2`: Key does not exist or has expired.
- `-1`: Key has no expiration.
- `0` or greater: Remaining TTL in seconds.

### 4.3 HTTP and CORS

The monitoring API supports:

- GET requests for retrieving monitoring information.
- OPTIONS requests for browser preflight handling.
- CORS access from `http://localhost:5173`.

Responses use JSON with UTF-8 encoding.

Cache-Control is configured as `no-store`.

## 5. Memory Monitoring

The monitoring system reports estimated storage memory usage.

### 5.1 Memory Estimation

MemoryStore calculates estimated usage by adding:

1. UTF-8 byte length of each key.
2. Estimated memory usage of its corresponding value.

The calculation is exposed through:

`getEstimatedMemoryUsageBytes()`

This represents estimated database storage usage, not actual JVM heap consumption.

### 5.2 Configurable Memory Threshold

The default monitoring threshold is:

`512 MB`

The threshold can be configured using a JVM system property:

`elysium.max-memory-bytes`

Example:

```powershell
mvn exec:java "-Dexec.mainClass=com.elysium.server.ElysiumServer" "-Delysium.max-memory-bytes=536870912"
```

The configured threshold is used for monitoring and does not enforce write restrictions.

### 5.3 Utilization Calculation

```text
Memory Utilization (%) =
    (Used Memory / Maximum Memory) * 100
```

Dashboard status thresholds:

| Utilization | Status |
|---|---|
| Below 75% | Normal |
| 75% to below 90% | Warning |
| 90% and above | Critical |

The reported percentage is not capped at 100%.

These thresholds are dashboard indicators only.

## 6. Frontend Dashboard

**Technology stack:**

- React
- TypeScript
- Vite
- Recharts
- CSS

The dashboard is located in:

`elysium-dashboard/`

### 6.1 Main Metrics

The dashboard displays:

- Total Keys
- Memory Usage
- Active Connections

### 6.2 Command Execution Chart

A bar chart displays command execution counts for:

- GET
- SET
- DEL
- INCR
- DECR
- EXPIRE

### 6.3 Command Distribution

A donut chart displays the relative distribution of executed commands.

### 6.4 Memory Utilization

The memory section displays:

- Used memory.
- Configured capacity.
- Memory utilization percentage.
- Progress bar.
- Normal, warning, and critical status.

### 6.5 Key Explorer

The Key Explorer displays stored keys in a table.

Columns:

- Key
- Type
- Value
- TTL

### 6.6 Key Type Distribution

A donut chart displays the distribution of stored data structures:

- STRING
- LIST
- SET
- HASH

The distribution is calculated from the key snapshot returned by the monitoring API.

## 7. Frontend API Integration

The frontend uses:

`src/services/monitoringService.ts`

The service provides:

- `fetchMonitoringInfo()`
- `fetchKeys()`

TypeScript interfaces are maintained in:

`src/types/monitoring.ts`

The dashboard uses React state and effects to retrieve and display monitoring data.

### Automatic Refresh

The dashboard refreshes monitoring information every two seconds.

The Key Explorer independently refreshes its key snapshot every two seconds.

The last successful metrics are retained when a subsequent monitoring request fails.

## 8. Project Structure

Relevant backend files:

```text
src/main/java/com/elysium/
├── command/
│   ├── CommandExecutor.java
│   ├── CommandParser.java
│   └── CommandType.java
├── metrics/
│   └── MemoryMetrics.java
├── monitor/
│   ├── MonitoringServer.java
│   └── KeyInfo.java
├── storage/
│   ├── MemoryStore.java
│   └── Entry.java
└── server/
    └── ElysiumServer.java
```

Relevant frontend files:

```text
elysium-dashboard/
└── src/
    ├── components/
    │   └── KeyExplorer.tsx
    ├── services/
    │   └── monitoringService.ts
    ├── types/
    │   └── monitoring.ts
    ├── App.tsx
    ├── App.css
    └── index.css
```

## 9. Running the System

### 9.1 Start the Java Backend

From the Elysium root directory:

```powershell
mvn clean compile
```

Start the server:

```powershell
mvn exec:java "-Dexec.mainClass=com.elysium.server.ElysiumServer"
```

Default ports:

| Service | Port |
|---|---|
| TCP Database Server | 6379 |
| Monitoring HTTP API | 8080 |

### 9.2 Verify Monitoring Endpoints

Open:

```text
http://localhost:8080/monitor/info
```

And:

```text
http://localhost:8080/monitor/keys
```

### 9.3 Start the React Dashboard

Open a second terminal:

```powershell
cd elysium-dashboard
npm install
npm run dev
```

Open:

```text
http://localhost:5173
```

## 10. Verification

The monitoring implementation was manually verified against the running Elysium server.

Verified functionality:

- Monitoring API returns database statistics.
- Key endpoint returns stored key snapshots.
- STRING, LIST, SET, and HASH values are displayed.
- Key type distribution reflects stored data.
- TTL decreases over time.
- Expired keys disappear from the Key Explorer.
- Memory statistics reflect changes in stored data.
- Configured memory threshold is returned by the API.
- Dashboard refreshes automatically.
- Existing metrics and charts continue to function.

## 11. Design Limitations

The following distinctions are important:

1. Memory usage is an estimate of stored key/value data, not JVM heap usage.
2. The configured memory threshold is informational and does not reject writes.
3. The monitoring API is intended for local development and currently uses a fixed development CORS origin.
4. Monitoring snapshots represent the state observed when the request is processed; concurrent database operations may change that state immediately afterward.
5. The dashboard currently uses periodic polling rather than WebSockets or server-sent events.

## 12. Future Improvements

Potential future improvements include:

- Historical memory usage graphs.
- Command latency metrics.
- More detailed connection monitoring.
- Search and filtering in Key Explorer.
- Pagination for large key collections.
- WebSocket-based live updates.
- Authentication for monitoring endpoints.
- Production-ready CORS and deployment configuration.
- More accurate JVM memory and object overhead measurements.

---

**End of Monitoring Documentation**
