
package com.elysium.persistence;

import java.util.Objects;

/**
 * One validated WAL transaction and its position in the file.
 */
public final class WalRecord {

    private final long sequenceNumber;
    private final long fileOffset;
    private final WalTransaction transaction;

    public WalRecord(
            long sequenceNumber,
            long fileOffset,
            WalTransaction transaction
    ) {
        if (sequenceNumber <= 0) {
            throw new IllegalArgumentException(
                    "Sequence number must be positive"
            );
        }

        if (fileOffset < 0) {
            throw new IllegalArgumentException(
                    "File offset cannot be negative"
            );
        }

        this.sequenceNumber = sequenceNumber;
        this.fileOffset = fileOffset;
        this.transaction = Objects.requireNonNull(
                transaction,
                "Transaction cannot be null"
        );
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public long getFileOffset() {
        return fileOffset;
    }

    public WalTransaction getTransaction() {
        return transaction;
    }
}
