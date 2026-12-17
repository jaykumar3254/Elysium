
package com.elysium.persistence;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.zip.CRC32;

/**
 * Read-only scanner for Elysium WAL files.
 *
 * Validates record framing, checksums, sequence numbers, and transaction
 * payloads. Never modifies the source file.
 */
public final class WalReader {

    private static final int MAGIC = 0x454C5957; // ELYW
    private static final int VERSION = 1;

    private static final int HEADER_SIZE =
            Integer.BYTES
                    + Integer.BYTES
                    + Long.BYTES
                    + Byte.BYTES
                    + Integer.BYTES;

    private static final int CHECKSUM_SIZE = Integer.BYTES;
    private static final int MAX_PAYLOAD_BYTES = 64 * 1024 * 1024;

    private WalReader() {
    }

    /**
     * Reads and validates all complete records in a WAL file.
     *
     * An incomplete final record is reported in the result.
     * Any other corruption causes IOException.
     */
    public static WalReadResult read(Path path) throws IOException {

        if (path == null) {
            throw new IllegalArgumentException(
                    "WAL path cannot be null"
            );
        }

        if (!Files.isRegularFile(path)) {
            throw new IOException(
                    "WAL file does not exist or is not a regular file: "
                            + path
            );
        }

        List<WalRecord> records = new ArrayList<>();

        try (FileChannel channel = FileChannel.open(
                path,
                StandardOpenOption.READ
        )) {
            long fileSize = channel.size();
            long position = 0L;
            long previousSequence = 0L;

            ByteBuffer header = ByteBuffer
                    .allocate(HEADER_SIZE)
                    .order(ByteOrder.BIG_ENDIAN);

            while (position < fileSize) {

                header.clear();

                if (!readFully(channel, header, position)) {
                    return incompleteResult(
                            records,
                            position
                    );
                }

                header.flip();

                int magic = header.getInt();
                int version = header.getInt();
                long sequence = header.getLong();
                byte typeCode = header.get();
                int payloadLength = header.getInt();

                if (magic != MAGIC) {
                    throw corruption(
                            "Invalid WAL signature at position " + position
                    );
                }

                if (version != VERSION) {
                    throw corruption(
                            "Unsupported WAL version at position "
                                    + position + ": " + version
                    );
                }

                if (sequence <= previousSequence) {
                    throw corruption(
                            "Invalid WAL sequence number at position "
                                    + position
                    );
                }

                WalRecordType recordType;

                try {
                    recordType = WalRecordType.fromCode(typeCode);
                } catch (IllegalArgumentException e) {
                    throw new IOException(
                            "Invalid WAL record type at position "
                                    + position,
                            e
                    );
                }

                if (recordType != WalRecordType.TRANSACTION) {
                    throw corruption(
                            "Unsupported WAL record type at position "
                                    + position
                    );
                }

                if (payloadLength < 0
                        || payloadLength > MAX_PAYLOAD_BYTES) {
                    throw corruption(
                            "Invalid WAL payload length at position "
                                    + position
                    );
                }

                long recordSize = (long) HEADER_SIZE
                        + payloadLength
                        + CHECKSUM_SIZE;

                if (recordSize > fileSize - position) {
                    return incompleteResult(records, position);
                }

                ByteBuffer payloadBuffer =
                        ByteBuffer.allocate(payloadLength);

                if (!readFully(
                        channel,
                        payloadBuffer,
                        position + HEADER_SIZE
                )) {
                    return incompleteResult(records, position);
                }

                byte[] payload = payloadBuffer.array();

                ByteBuffer checksumBuffer = ByteBuffer
                        .allocate(CHECKSUM_SIZE)
                        .order(ByteOrder.BIG_ENDIAN);

                if (!readFully(
                        channel,
                        checksumBuffer,
                        position + HEADER_SIZE + payloadLength
                )) {
                    return incompleteResult(records, position);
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
                    throw corruption(
                            "WAL checksum mismatch at position " + position
                    );
                }

                WalTransaction transaction;

                try {
                    transaction = WalTransactionCodec.decode(payload);
                } catch (IOException e) {
                    throw new IOException(
                            "Invalid WAL transaction at position "
                                    + position,
                            e
                    );
                }

                records.add(new WalRecord(
                        sequence,
                        position,
                        transaction
                ));

                previousSequence = sequence;
                position += recordSize;
            }

            return new WalReadResult(
                    records,
                    position,
                    OptionalLong.empty()
            );
        }
    }

    private static WalReadResult incompleteResult(
            List<WalRecord> records,
            long offset
    ) {
        return new WalReadResult(
                records,
                offset,
                OptionalLong.of(offset)
        );
    }

    private static boolean readFully(
            FileChannel channel,
            ByteBuffer buffer,
            long position
    ) throws IOException {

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

    private static IOException corruption(String message) {
        return new IOException(message);
    }
}
