package com.elysium.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * Coordinates durable Write-Ahead Log (WAL) appends and read-only scanning.
 *
 * Delegates low-level framing, checksums, and fsync to {@link WalWriter}
 * and validation/reading to {@link WalReader}.
 */
public final class WALManager implements AutoCloseable {

    private final Path walPath;
    private WalWriter writer;
    private boolean closed;

    public WALManager(Path walPath) {
        this.walPath = Objects.requireNonNull(walPath, "WAL path cannot be null")
                .toAbsolutePath()
                .normalize();
    }

    /**
     * Returns the path to the managed WAL file.
     */
    public Path getWalPath() {
        return walPath;
    }

    /**
     * Ensures the underlying {@link WalWriter} is open and ready for appends.
     */
    public synchronized void open() throws IOException {
        ensureNotClosed();
        if (writer == null) {
            writer = new WalWriter(walPath);
        }
    }

    /**
     * Encodes and durably appends a transaction to the WAL.
     *
     * @param transaction non-null transaction containing one or more operations
     * @return committed sequence number
     */
    public synchronized long append(WalTransaction transaction) throws IOException {
        ensureNotClosed();
        Objects.requireNonNull(transaction, "WAL transaction cannot be null");

        if (writer == null) {
            writer = new WalWriter(walPath);
        }

        byte[] payload = WalTransactionCodec.encode(transaction);
        return writer.append(payload);
    }

    /**
     * Convenience overload to append a single operation as a transaction.
     */
    public synchronized long append(WalTransaction.Operation operation) throws IOException {
        Objects.requireNonNull(operation, "WAL operation cannot be null");
        return append(new WalTransaction(List.of(operation)));
    }

    /**
     * Reads and validates all complete records currently in the WAL file.
     * If the WAL file does not exist yet, returns an empty result.
     */
    public synchronized WalReadResult readAll() throws IOException {
        if (!Files.exists(walPath)) {
            return new WalReadResult(List.of(), 0L, OptionalLong.empty());
        }
        return WalReader.read(walPath);
    }

    /**
     * Returns the last committed sequence number if the writer is open.
     */
    public synchronized long getLastSequenceNumber() {
        if (writer == null) {
            return 0L;
        }
        return writer.getLastSequenceNumber();
    }

    /**
     * Returns whether the WAL writer is currently open.
     */
    public synchronized boolean isOpen() {
        return !closed && writer != null;
    }

    /**
     * Truncates/deletes the WAL file after a successful snapshot checkpoint
     * and resets the writer so subsequent writes start fresh.
     */
    public synchronized void reset() throws IOException {
        ensureNotClosed();
        if (writer != null) {
            writer.close();
            writer = null;
        }
        Files.deleteIfExists(walPath);
    }

    private void ensureNotClosed() throws IOException {
        if (closed) {
            throw new IOException("WALManager is closed");
        }
    }

    @Override
    public synchronized void close() throws IOException {
        if (!closed) {
            closed = true;
            if (writer != null) {
                writer.close();
                writer = null;
            }
        }
    }
}