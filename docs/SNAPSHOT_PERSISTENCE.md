
@'
# Snapshot Persistence

## 1. Overview

Elysium implements snapshot-based persistence to preserve the in-memory database state across server restarts.

The snapshot subsystem serializes the current state of the MemoryStore into a versioned binary file. During server startup, Elysium checks for an existing snapshot and restores its contents before accepting client connections.

The implementation is located in:

- `com.elysium.persistence.SnapshotManager`
- `com.elysium.persistence.SnapshotData`
- `com.elysium.storage.MemoryStore`
- `com.elysium.storage.LRUEvictionPolicy`
- `com.elysium.server.ElysiumServer`

## 2. Design Goals

The snapshot implementation follows these principles:

- Preserve all supported data types.
- Preserve key expiration timestamps.
- Preserve LRU eviction order.
- Detect corrupted or incompatible snapshot files.
- Avoid Java native object serialization.
- Validate snapshot data before modifying live storage.
- Avoid holding the storage lock during disk writes.
- Replace snapshot files safely using a temporary file.

## 3. Snapshot File Format

Elysium uses a custom, versioned binary format implemented with Java's `DataOutputStream` and `DataInputStream`.

The format consists of a header, serialized entries, LRU metadata, and a checksum.

### 3.1 Header

| Field | Type | Description |
|---|---|---|
| Magic number | 4 bytes | Identifies an Elysium snapshot (`0x454C5953`, ELYS) |
| Version | 4 bytes | Snapshot format version; currently `1` |
| Entry count | 4 bytes | Number of serialized key-value entries |

### 3.2 Entry Structure

Each entry contains:

| Field | Type | Description |
|---|---|---|
| Key | Length-prefixed UTF-8 | Database key |
| Expiration timestamp | 8 bytes | Absolute expiration time in milliseconds |
| Value type | 1 byte | Identifies the serialized value type |
| Value data | Variable | Serialized contents of the value |

Supported type tags:

| Type tag | Value type | Serialized contents |
|---|---|---|
| 1 | STRING | String value |
| 2 | LIST | Number of elements followed by each element |
| 3 | SET | Number of members followed by each member |
| 4 | HASH | Number of field-value pairs followed by each pair |

Strings are encoded as UTF-8 with an explicit length prefix.

### 3.3 LRU Metadata

After all entries, the snapshot stores the LRU access order.

This allows the storage engine to preserve its eviction ordering after restoration.

The access order contains the keys tracked by the LRU eviction policy.

### 3.4 Checksum

A CRC32 checksum is calculated over the serialized snapshot body.

The checksum is appended to the end of the file as an eight-byte value.

During loading, Elysium recalculates the checksum and compares it with the stored value. A mismatch causes snapshot loading to fail.

## 4. Snapshot Creation

Snapshot creation is handled by `MemoryStore.createSnapshot()`.

The process is:

1. Acquire the storage memory lock.
2. Remove expired entries.
3. Copy the current entries into an independent snapshot representation.
4. Preserve the LRU access order.
5. Release the storage lock.
6. Return the immutable snapshot data.

Values are copied so subsequent mutations to the live store do not modify an already-created snapshot.

Disk serialization is performed separately by `SnapshotManager.save()`.

This keeps disk I/O outside the storage memory lock.

## 5. Writing a Snapshot

The `SnapshotManager.save()` method writes the snapshot to disk.

The process is:

1. Validate snapshot metadata.
2. Serialize the header and entries.
3. Serialize LRU metadata.
4. Calculate the CRC32 checksum.
5. Write the result to a temporary file.
6. Replace the target snapshot using an atomic move when supported by the filesystem.

If atomic replacement is unsupported, the implementation falls back to a regular replacement move.

This reduces the risk of leaving a partially written target snapshot.

## 6. Snapshot Restoration

Snapshot restoration occurs during `ElysiumServer.start()`.

The server checks for the configured snapshot file before opening the TCP server socket.

If the file does not exist, Elysium starts with an empty store.

If a snapshot exists, the following operations take place:

1. Read the snapshot file.
2. Validate the file size.
3. Verify the magic number and format version.
4. Validate entry counts and collection sizes.
5. Deserialize supported value types.
6. Validate the LRU metadata.
7. Verify the CRC32 checksum.
8. Pass the validated snapshot to `MemoryStore.restoreSnapshot()`.
9. Restore entries and their LRU ordering.
10. Discard entries whose expiration timestamps have already passed.

The server starts accepting client connections only after restoration succeeds.

A corrupted, incompatible, or otherwise invalid snapshot causes startup restoration to fail rather than silently starting with incomplete data.

## 7. TTL Preservation

Expiration timestamps are stored as absolute Unix epoch timestamps in milliseconds.

The snapshot does not convert expiration into a new relative duration.

When restoring:

- Entries with future expiration timestamps are restored.
- Entries whose expiration timestamps have passed are discarded.
- Entries without expiration retain their non-expiring state.

This prevents expired entries from becoming valid again after a restart.

## 8. Memory Limits and LRU Restoration

Snapshot restoration respects the configured MemoryStore memory limit.

Before replacing the live store, the restoration process calculates the memory requirements of the candidate entries.

If the snapshot exceeds the configured memory limit, restoration is rejected.

The existing store remains unchanged when validation or memory-limit checks fail.

Restoration also reconstructs the saved LRU access order. Loading a snapshot does not count restored entries as newly evicted keys.

## 9. Configuration

The default snapshot path is:

`data/elysium.snapshot`

The path can be overridden using the JVM system property:

`elysium.snapshot-file`

Example:

```powershell
mvn exec:java "-Dexec.mainClass=com.elysium.server.ElysiumServer" "-Delysium.snapshot-file=data/custom.snapshot"
```

The snapshot format currently defines these limits:

| Limit | Value |
|---|---:|
| Maximum entries | 1,000,000 |
| Maximum collection size | 1,000,000 |
| Maximum UTF-8 string length | 64 MiB |
| Maximum snapshot file size | 512 MiB |

These limits protect the loader from unreasonable allocation requests and oversized input files.

## 10. Saving and Loading API

The primary persistence APIs are:

```java
SnapshotData snapshot = memoryStore.createSnapshot();

SnapshotManager.save(snapshot, snapshotPath);

SnapshotData loaded = SnapshotManager.load(snapshotPath);

memoryStore.restoreSnapshot(loaded);
```

The server also exposes:

```java
server.saveSnapshot();
```

This method creates and writes a snapshot using the server's configured snapshot path.

## 11. Current Limitations

The current snapshot implementation has the following limitations:

- Snapshot saving is explicitly triggered through `saveSnapshot()`.
- Automatic snapshot saving during graceful server shutdown is not implemented.
- Snapshot persistence is not a continuous durability mechanism.
- Changes made after the most recent snapshot can be lost if the process terminates unexpectedly.
- A Write-Ahead Log (WAL) is not yet integrated.
- The snapshot format currently supports version 1 only.
- Snapshot compatibility with future formats will require explicit version handling and migration decisions.
- Atomic file replacement depends on filesystem support.

## 12. Testing

Snapshot persistence is covered by automated tests for:

- Serialization and deserialization of STRING, LIST, SET, and HASH values.
- TTL timestamp preservation.
- Empty snapshots.
- Large snapshots.
- Checksum corruption detection.
- Missing snapshot files.
- Invalid LRU metadata.
- Snapshot data isolation.
- LRU ordering restoration.
- Expired entry removal.
- Memory-limit validation.
- Startup restoration.
- Persistence across server restarts.

Run the complete test suite:

```powershell
mvn clean test
```

The latest reported result during implementation was 298 passing tests.

## 13. Future Improvements

Potential improvements include:

- Automatic periodic snapshots.
- Automatic snapshot saving during graceful shutdown.
- Write-Ahead Log integration.
- Incremental persistence.
- Snapshot format migration support.
- Additional crash-recovery testing.
- Stronger validation of malformed UTF-8 input.

---

**Status:** Snapshot persistence implemented and tested.

**Format version:** 1

**Primary package:** `com.elysium.persistence`
'@ | Set-Content -Path docs/SNAPSHOT_PERSISTENCE.md -Encoding utf8
