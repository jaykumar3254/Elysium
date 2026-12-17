# Elysium Benchmark Report

## 1. Test Environment

- **Server:** `ElysiumServer` (TCP port `6379`, WAL durability enabled with `FileChannel.force(true)`)
- **Host:** Localhost (`127.0.0.1`), Windows
- **Workloads:** `SET`, `GET`, `DEL`
- **Runners:**
  - Single-client: `com.elysium.benchmark.ElysiumBenchmark` (`2,000` ops/workload, `200` warm-up ops)
  - Concurrent: `com.elysium.benchmark.ElysiumConcurrentBenchmark` (`10` clients × `500` ops = `5,000` ops/workload)

## 2. Single-Client Results (`ElysiumBenchmark`)

| Operation | Throughput | Avg Latency | p50 Latency | p95 Latency | p99 Latency |
| --- | ---: | ---: | ---: | ---: | ---: |
| `SET` | 705.9 ops/sec | 1.406 ms | 1.349 ms | 1.816 ms | 2.454 ms |
| `GET` | 5,127.4 ops/sec | 0.192 ms | 0.152 ms | 0.368 ms | 0.710 ms |
| `DEL` | 837.5 ops/sec | 1.186 ms | 1.207 ms | 1.534 ms | 1.788 ms |

## 3. Concurrent Results — 10 Clients (`ElysiumConcurrentBenchmark`)

| Operation | Throughput | Avg Latency | p50 Latency | p95 Latency | p99 Latency |
| --- | ---: | ---: | ---: | ---: | ---: |
| `SET` | 738.1 ops/sec | 13.435 ms | 13.155 ms | 17.096 ms | 22.789 ms |
| `GET` | 9,449.2 ops/sec | 1.026 ms | 1.062 ms | 1.871 ms | 2.878 ms |
| `DEL` | 1,008.8 ops/sec | 9.878 ms | 9.640 ms | 11.476 ms | 14.502 ms |

## 4. Key Observations

1. **Read scaling:** Concurrent `GET` throughput increased by **84%** (`5,127.4` → `9,449.2 ops/sec`) under 10 concurrent clients because reads are served directly from memory without disk I/O.
2. **Write bottleneck (expected):** `SET` (`~706` → `~738 ops/sec`) and `DEL` (`~838` → `~1,009 ops/sec`) are bound by the synchronous `FileChannel.force(true)` fsync executed under `memoryLock` for every mutating command.
3. **Tail latency under contention:** Under 10 clients, `SET` p50 latency rises from `1.349 ms` to `13.155 ms` (~10×) because clients queue behind the lock while each fsync completes.

## 5. How to Reproduce

```powershell
# Compile
mvn compile

# Terminal 1: Start server
java -cp target/classes com.elysium.server.ElysiumServer

# Terminal 2: Single-client benchmark (2000 ops per workload)
java -cp target/classes com.elysium.benchmark.ElysiumBenchmark 127.0.0.1 6379 2000

# Terminal 2: Concurrent benchmark (10 clients x 500 ops per workload)
java -cp target/classes com.elysium.benchmark.ElysiumConcurrentBenchmark 127.0.0.1 6379 10 500
```