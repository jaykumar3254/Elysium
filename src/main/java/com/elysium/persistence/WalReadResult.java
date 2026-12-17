
package com.elysium.persistence;

import java.util.List;
import java.util.OptionalLong;

/**
 * Immutable result of scanning a WAL file.
 */
public final class WalReadResult {

    private final List<WalRecord> records;
    private final long validBytes;
    private final OptionalLong incompleteTailOffset;

    public WalReadResult(
            List<WalRecord> records,
            long validBytes,
            OptionalLong incompleteTailOffset
    ) {
        this.records = List.copyOf(records);

        if (validBytes < 0) {
            throw new IllegalArgumentException(
                    "Valid byte count cannot be negative"
            );
        }

        this.validBytes = validBytes;
        this.incompleteTailOffset = incompleteTailOffset;
    }

    public List<WalRecord> getRecords() {
        return records;
    }

    /**
     * Number of bytes belonging to complete, validated records.
     */
    public long getValidBytes() {
        return validBytes;
    }

    /**
     * Present when the final record is incomplete.
     * The offset identifies where that record begins.
     */
    public OptionalLong getIncompleteTailOffset() {
        return incompleteTailOffset;
    }

    public boolean hasIncompleteTail() {
        return incompleteTailOffset.isPresent();
    }

    public long getLastSequenceNumber() {
        return records.isEmpty()
                ? 0L
                : records.get(records.size() - 1).getSequenceNumber();
    }
}
