# Durability and Recovery Sequence

This document describes how Elysium guarantees durability for mutating operations and how state is reconstructed after a graceful shutdown or crash.

## 1. Persistence Components

| Component | Responsibility |
| --- | --- |
| `SnapshotManager` | Saves and loads full point-in-time snapshots of `MemoryStore` (`data/elysium.snapshot`). |
| `WALManager` | Coordinates durable appends, read-only scanning, and checkpoint resets for the Write-Ahead Log (`data/elysium.wal`). |
| `WalWriter` | Frames versioned records with magic bytes (`ELYW`), sequence numbers, CRC32 checksums, and forces writes to disk (`channel.force(true)`). |
| `WalReader` | Validates framing, sequence monotonicity, checksums, and decodes transaction payloads without modifying the file. |

## 2. Write Path (Durability Guarantee)

Every mutating operation in `MemoryStore` executes under `memoryLock`:

1. Validate the operation and compute any resulting state changes (including lazy expirations and LRU evictions triggered by `ensureCapacity`).
2. Group those changes into an immutable `WalTransaction`.
3. Call `WALManager.append(...)`, which encodes the transaction via `WalTransactionCodec` and forces the bytes to storage via `FileChannel.force(true)`.
4. **Only after the WAL write succeeds** is the in-memory `storage` map and `LRUEvictionPolicy` updated.

If a WAL append fails with an `IOException`, `MemoryStore` throws an `UncheckedIOException` before mutating in-memory state, keeping memory and disk consistent.

## 3. Checkpointing (Snapshot + WAL Reset)

When `ElysiumServer.saveSnapshot()` runs:

1. `MemoryStore.createSnapshot()` captures a consistent, deep-copied snapshot (excluding expired entries).
2. `SnapshotManager.save(...)` writes the snapshot file to disk.
3. `WALManager.reset()` closes the writer and deletes the old WAL file so future mutations start a fresh log on top of the new snapshot.

## 4. Startup Recovery Sequence

When `ElysiumServer.start()` runs, recovery proceeds in strict order:

1. **Restore Snapshot (`restoreSnapshotIfPresent`)**
   - If `elysium.snapshot` exists, `SnapshotManager.load(...)` validates and restores it into `MemoryStore`.
   - If it does not exist, the store starts empty.
2. **Replay WAL (`replayWalIfPresent`)**
   - If `elysium.wal` exists, `WALManager.readAll()` scans and validates every complete record via `WalReader`.
   - `MemoryStore.replayWal(...)` applies `PUT`, `DELETE`, and `ACCESS` operations in sequence order **without** re-appending them to the WAL.
   - Expired `PUT` entries are skipped and removed if present.
   - If an incomplete trailing record is found (e.g., crash mid-write), all valid records before `getIncompleteTailOffset()` are replayed and the offset is logged.
   - If a checksum mismatch or framing corruption is detected, startup fails fast with an `IOException`.
3. **Open WAL Writer**
   - `WALManager.open()` opens the WAL writer at the last valid sequence number and attaches it to `MemoryStore` for new mutations.
4. **Start Services**
   - Bind the TCP server socket, start `MonitoringServer`, and start `ExpirationWorker`.

## 5. Failure Modes & Handling

- **Clean shutdown:** All mutations prior to shutdown are already forced to the WAL. Next restart replays them identically.
- **Crash mid-write (incomplete final record):** `WalReader` reports `hasIncompleteTail() == true`; all earlier complete records recover cleanly.
- **Bit corruption / checksum mismatch:** `WalReader` throws `IOException` to prevent silent data corruption.