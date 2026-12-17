package com.elysium.persistence;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.zip.CRC32;

/**
 * Appends durable, versioned transaction records to the WAL.
 *
 * Each append is serialized and forced to storage before returning.
 */
public final class WalWriter implements AutoCloseable {

    private static final int MAGIC = 0x454C5957; // ELYW
    private static final int VERSION = 1;

    private static final int HEADER_SIZE =
            Integer.BYTES
                    + Integer.BYTES
                    + Long.BYTES
                    + Byte.BYTES
                    + Integer.BYTES;

    private static final int CHECKSUM_SIZE = Integer.BYTES;

    private static final int MAX_PAYLOAD_BYTES =
            64 * 1024 * 1024;

    private final FileChannel channel;

    private long lastSequenceNumber;

    private boolean closed;
    private boolean failed;

    public WalWriter(Path path) throws IOException {

        Objects.requireNonNull(path, "WAL path cannot be null");

        Path absolutePath = path.toAbsolutePath();
        Path parent = absolutePath.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        channel = FileChannel.open(
                absolutePath,
                StandardOpenOption.CREATE,
                StandardOpenOption.READ,
                StandardOpenOption.WRITE
        );

        try {
            lastSequenceNumber = inspectExistingRecords();
            channel.position(channel.size());

        } catch (IOException | RuntimeException e) {
            channel.close();
            throw e;
        }
    }

    /**
     * Appends one complete transaction payload.
     *
     * @return committed sequence number
     */
    public synchronized long append(byte[] payload)
            throws IOException {

        ensureWritable();

        Objects.requireNonNull(
                payload,
                "WAL payload cannot be null"
        );

        if (payload.length > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException(
                    "WAL payload exceeds maximum size"
            );
        }

        long nextSequence = Math.addExact(
                lastSequenceNumber,
                1L
        );

        byte[] record = encodeRecord(
                nextSequence,
                WalRecordType.TRANSACTION,
                payload
        );

        try {
            channel.position(channel.size());

            ByteBuffer buffer = ByteBuffer.wrap(record);

            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }

            // Durability boundary.
            channel.force(true);

            lastSequenceNumber = nextSequence;

            return nextSequence;

        } catch (IOException e) {
            // A partial record may exist. Do not append again.
            failed = true;
            throw e;
        }
    }

    public synchronized long getLastSequenceNumber() {
        return lastSequenceNumber;
    }

    private byte[] encodeRecord(
            long sequence,
            WalRecordType type,
            byte[] payload) {

        ByteBuffer metadata = ByteBuffer
                .allocate(HEADER_SIZE - Integer.BYTES)
                .order(ByteOrder.BIG_ENDIAN);

        metadata.putInt(VERSION);
        metadata.putLong(sequence);
        metadata.put(type.getCode());
        metadata.putInt(payload.length);

        byte[] metadataBytes = metadata.array();

        CRC32 crc = new CRC32();
        crc.update(metadataBytes);
        crc.update(payload);

        ByteBuffer record = ByteBuffer
                .allocate(
                        HEADER_SIZE
                                + payload.length
                                + CHECKSUM_SIZE
                )
                .order(ByteOrder.BIG_ENDIAN);

        record.putInt(MAGIC);
        record.put(metadataBytes);
        record.put(payload);
        record.putInt((int) crc.getValue());

        return record.array();
    }

    /**
     * Validates existing WAL records and discovers the last sequence.
     *
     * This method never modifies or truncates the existing file.
     */
    private long inspectExistingRecords() throws IOException {

        long position = 0L;
        long previousSequence = 0L;
        long fileSize = channel.size();

        ByteBuffer header = ByteBuffer
                .allocate(HEADER_SIZE)
                .order(ByteOrder.BIG_ENDIAN);

        while (position < fileSize) {

            header.clear();

            if (!readFully(header, position)) {
                throw new IOException(
                        "Incomplete WAL record header"
                );
            }

            header.flip();

            int magic = header.getInt();
            int version = header.getInt();
            long sequence = header.getLong();
            byte typeCode = header.get();
            int payloadLength = header.getInt();

            if (magic != MAGIC) {
                throw new IOException("Invalid WAL signature");
            }

            if (version != VERSION) {
                throw new IOException(
                        "Unsupported WAL version: " + version
                );
            }

            if (sequence <= previousSequence) {
                throw new IOException(
                        "Invalid WAL sequence number"
                );
            }

            try {
                WalRecordType.fromCode(typeCode);
            } catch (IllegalArgumentException e) {
                throw new IOException(
                        "Invalid WAL record type",
                        e
                );
            }

            if (payloadLength < 0
                    || payloadLength > MAX_PAYLOAD_BYTES) {

                throw new IOException(
                        "Invalid WAL payload length"
                );
            }

            long recordSize = (long) HEADER_SIZE
                    + payloadLength
                    + CHECKSUM_SIZE;

            if (recordSize > fileSize - position) {
                throw new IOException(
                        "Incomplete WAL record"
                );
            }

            ByteBuffer payloadBuffer =
                    ByteBuffer.allocate(payloadLength);

            if (!readFully(
                    payloadBuffer,
                    position + HEADER_SIZE)) {

                throw new IOException(
                        "Incomplete WAL payload"
                );
            }

            byte[] payload = payloadBuffer.array();

            ByteBuffer checksumBuffer = ByteBuffer
                    .allocate(CHECKSUM_SIZE)
                    .order(ByteOrder.BIG_ENDIAN);

            if (!readFully(
                    checksumBuffer,
                    position + HEADER_SIZE + payloadLength)) {

                throw new IOException(
                        "Incomplete WAL checksum"
                );
            }

            checksumBuffer.flip();

            int expectedChecksum = checksumBuffer.getInt();

            ByteBuffer metadata = ByteBuffer
                    .allocate(HEADER_SIZE - Integer.BYTES)
                    .order(ByteOrder.BIG_ENDIAN);

            metadata.putInt(version);
            metadata.putLong(sequence);
            metadata.put(typeCode);
            metadata.putInt(payloadLength);

            CRC32 crc = new CRC32();
            crc.update(metadata.array());
            crc.update(payload);

            if ((int) crc.getValue() != expectedChecksum) {
                throw new IOException(
                        "WAL checksum mismatch at position "
                                + position
                );
            }

            previousSequence = sequence;
            position += recordSize;
        }

        return previousSequence;
    }

    private boolean readFully(
            ByteBuffer buffer,
            long position) throws IOException {

        while (buffer.hasRemaining()) {

            int bytesRead = channel.read(buffer, position);

            if (bytesRead < 0) {
                return false;
            }

            if (bytesRead == 0) {
                continue;
            }

            position += bytesRead;
        }

        return true;
    }

    private void ensureWritable() throws IOException {

        if (closed) {
            throw new IOException("WAL writer is closed");
        }

        if (failed) {
            throw new IOException(
                    "WAL writer is unusable after a failed append"
            );
        }
    }

    @Override
    public synchronized void close() throws IOException {

        if (!closed) {
            closed = true;
            channel.close();
        }
    }
}