# Elysium Documentation

This directory contains technical documentation and specifications for Elysium across development phases.

## Structure

- `ARCHITECTURE.md` â€” System architecture describing Client â†’ Server â†’ Command â†’ Storage flows (Phase 1, Task 5).
- `memory.md` â€” JVM memory model, heap analysis, object overhead, and GC observations (Phase 2, Task 9).
- `protocol.md` â€” Command protocol specifications, serialization format, and response codes (Phase 4).
- `concurrency.md` â€” Threading model, thread-safe data structures, and race condition analysis (Phase 5).
- `persistence.md` â€” Snapshot (RDB) and Write-Ahead Log (WAL) durability design (Phases 12 & 13).
- `deployment.md` â€” Containerization, networking, and cloud deployment guides (Phases 16 & 17).
- `MONITORING.md` â€” Monitoring API, memory metrics, key explorer, and React dashboard documentation (Phase 10).
- `SNAPSHOT_PERSISTENCE.md` â€” Versioned binary snapshot format, serialization, restoration, TTL preservation, LRU metadata, and persistence limitations (Phase 12).
