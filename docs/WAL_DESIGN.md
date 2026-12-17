# Elysium - Write-Ahead Log (WAL) Design

## 1. Objective

The Write-Ahead Log provides crash recovery for Elysium.

Every committed state transition must be recorded durably before
the corresponding in-memory mutation is applied.

The WAL must preserve:
- Key-value state and data types
- Absolute expiration timestamps
- LRU eviction decisions
- LRU access order
- Transaction ordering

## 2. Design Principles

1. WAL records represent state transitions, not raw commands.
2. Every transaction receives a monotonically increasing sequence number.
3. A transaction is appended and forced to disk before its changes are
   applied to MemoryStore.
4. Failed operations must not produce committed WAL transactions.
5. Related changes, including evictions, belong to one transaction.
6. Recovery must ignore incomplete or invalid trailing records.
7. WAL records must be versioned for future compatibility.

## 3. Binary Record Format

Each WAL transaction uses the following structure:

| Field | Size | Description |
|---|---:|---|
| Magic | 4 bytes | WAL format identifier |
| Version | 4 bytes | Format version |
| Sequence Number | 8 bytes | Monotonically increasing transaction ID |
| Record Type | 1 byte | Transaction record type |
| Payload Length | 4 bytes | Payload size in bytes |
| Payload | Variable | Encoded state transitions |
| CRC32 | 4 bytes | Checksum of metadata and payload |

The initial format version is 1. CRC32 covers the version, sequence number, record type, payload length, and payload. It excludes the magic identifier and checksum field.

The WAL magic identifier must be distinct from the snapshot format
identifier.

## 4. Transaction Operations

The initial transaction operation types are:

### PUT
Stores a complete entry:
- Key
- Value type
- Serialized value
- Absolute expiration timestamp

### DELETE
Removes a key from the store.

### ACCESS
Records an LRU access-order change for a key.

ACCESS is important because a successful read may change the eviction
order even though it does not change the stored value.

Only operations that actually update the LRU order should generate
ACCESS transitions.

### BATCH
Groups multiple state transitions into one atomic transaction.

A BATCH may contain:
- PUT operations
- DELETE operations
- ACCESS operations

For example, inserting a new key may require evicting an existing key.
The eviction and insertion must be represented in the same transaction.

## 5. LRU Persistence

The WAL must preserve the exact LRU access order.

Whenever an operation changes access order, the resulting ACCESS
transition must be logged.

This includes applicable successful read operations and write operations.

During recovery, ACCESS transitions must be replayed in transaction
sequence order.

The recovered LRU order must match the order produced by replaying
the committed transactions.

Expired or deleted keys must not remain in the recovered LRU structure.

## 6. Mutation Lifecycle

All mutation planning and application must be coordinated under
MemoryStore's memoryLock.

The intended lifecycle is:

1. Validate the requested operation.
2. Prepare the resulting entry or collection state.
3. Calculate memory requirements.
4. Determine required LRU evictions without applying them.
5. Build the complete WAL transaction.
6. Append the transaction and force it to durable storage.
7. Apply evictions and the requested state transition.
8. Return the successful result.

If WAL persistence fails, the in-memory mutation must not be applied.

Capacity planning must be separated from capacity application.
The existing ensureCapacity method currently performs both planning
and eviction, so it must be refactored before WAL integration.

## 7. Expiration

Expiration is represented by absolute epoch timestamps in milliseconds.

WAL records must preserve these timestamps rather than storing
relative TTL durations.

During recovery:
- Entries whose expiration timestamps are in the past are excluded.
- Entries without expiration remain persistent.
- Expired-entry cleanup does not require a separate DELETE record.

## 8. Snapshot Integration

Snapshots and WAL recovery must work together.

The snapshot must identify the highest WAL sequence number represented
by its state.

Recovery should:
1. Load the latest valid snapshot.
2. Read its recorded sequence number.
3. Replay valid WAL transactions with greater sequence numbers.
4. Restore expiration metadata.
5. Restore LRU access order.
6. Exclude expired entries.

This prevents transactions already represented in a snapshot from
being replayed twice.

## 9. Corruption and Incomplete Records

The WAL reader must validate:
- Magic identifier
- Format version
- Record type
- Payload length
- CRC32 checksum
- Transaction sequence

An incomplete trailing record must not be replayed.

A corrupted record must never be applied as a valid transaction.

The recovery implementation must distinguish an incomplete trailing
record from corruption in the middle of the WAL. Silent data loss
must not be treated as successful recovery.

## 10. Durability and Concurrency

WAL appends must be serialized.

A transaction must be fully written and forced to disk before its
in-memory changes are applied.

The implementation must define and test behavior for:
- Partial writes
- Disk I/O failures
- Process crashes
- Duplicate or out-of-order sequence numbers
- Recovery after snapshot creation

## 11. Planned Implementation

| Task | Description |
|---|---|
| 106 | Design WAL record format |
| 107 | Implement WAL writer |
| 108 | Append mutation records |
| 109 | Implement WAL replay |
| 110 | Recover state from WAL |
| 111 | Handle incomplete and corrupted records |
| 112 | Test crash recovery |
| 113 | Document WAL design and limitations |

## 12. Important Limitations

The initial WAL implementation does not imply:
- Replication
- Distributed consensus
- Multi-process concurrent writers
- Automatic WAL compaction
- Automatic snapshot scheduling

These are separate capabilities and must not be assumed.
