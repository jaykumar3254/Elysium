
package com.elysium.persistence;

import com.elysium.model.HashValue;
import com.elysium.model.ListValue;
import com.elysium.model.SetValue;
import com.elysium.model.StringValue;
import com.elysium.model.Value;
import com.elysium.storage.Entry;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * Reads and writes versioned Elysium binary snapshots.
 */
public final class SnapshotManager {

    private static final int MAGIC = 0x454C5953; // ELYS
    private static final int VERSION = 2;
    private static final int LEGACY_VERSION = 1;

    private static final byte STRING = 1;
    private static final byte LIST = 2;
    private static final byte SET = 3;
    private static final byte HASH = 4;

    private static final int MAX_ENTRIES = 1_000_000;
    private static final int MAX_COLLECTION_SIZE = 1_000_000;
    private static final int MAX_STRING_BYTES = 64 * 1024 * 1024;
    private static final long MAX_FILE_BYTES = 512L * 1024 * 1024;

    private SnapshotManager() {
    }

    /**
     * Writes a snapshot safely using a temporary file.
     */
    public static void save(SnapshotData snapshot, Path target)
            throws IOException {

        if (snapshot == null || target == null) {
            throw new IllegalArgumentException(
                    "Snapshot and target cannot be null");
        }

        byte[] fileBytes = encode(snapshot);

        Path absoluteTarget = target.toAbsolutePath();
        Path parent = absoluteTarget.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path temporary = Files.createTempFile(
                parent,
                absoluteTarget.getFileName().toString(),
                ".tmp");

        try {
            Files.write(temporary, fileBytes);

            try {
                Files.move(
                        temporary,
                        absoluteTarget,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(
                        temporary,
                        absoluteTarget,
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Loads and validates a complete snapshot.
     * Does not modify a MemoryStore.
     */
    public static SnapshotData load(Path source) throws IOException {

        if (source == null || !Files.isRegularFile(source)) {
            throw new IOException("Snapshot file does not exist");
        }

        long fileSize = Files.size(source);

        if (fileSize < 20 || fileSize > MAX_FILE_BYTES) {
            throw new IOException("Invalid snapshot file size");
        }

        return decode(Files.readAllBytes(source));
    }

    private static byte[] encode(SnapshotData snapshot)
            throws IOException {

        Map<String, Entry> entries = snapshot.getEntries();
        List<String> accessOrder = snapshot.getAccessOrder();

        validateAccessOrder(entries, accessOrder);

        ByteArrayOutputStream bodyBuffer = new ByteArrayOutputStream();

        try (DataOutputStream out =
                     new DataOutputStream(bodyBuffer)) {

            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeLong(snapshot.getLastWalSequenceNumber());
            out.writeInt(entries.size());

            for (Map.Entry<String, Entry> item : entries.entrySet()) {
                writeString(out, item.getKey());

                Entry entry = item.getValue();

                out.writeLong(entry.getExpiresAtMillis());
                writeValue(out, entry.getValue());
            }

            out.writeInt(accessOrder.size());

            for (String key : accessOrder) {
                writeString(out, key);
            }
        }

        byte[] body = bodyBuffer.toByteArray();

        CRC32 crc = new CRC32();
        crc.update(body);

        ByteArrayOutputStream fileBuffer =
                new ByteArrayOutputStream(body.length + Long.BYTES);

        fileBuffer.write(body);

        try (DataOutputStream out = new DataOutputStream(fileBuffer)) {
            out.writeLong(crc.getValue());
        }

        return fileBuffer.toByteArray();
    }

    private static SnapshotData decode(byte[] fileBytes)
            throws IOException {

        if (fileBytes.length < 20) {
            throw new IOException("Snapshot is too small");
        }

        int bodyLength = fileBytes.length - Long.BYTES;

        CRC32 crc = new CRC32();
        crc.update(fileBytes, 0, bodyLength);

        long expectedChecksum;

        try (DataInputStream checksumInput = new DataInputStream(
                new ByteArrayInputStream(
                        fileBytes, bodyLength, Long.BYTES))) {

            expectedChecksum = checksumInput.readLong();
        }

        if (crc.getValue() != expectedChecksum) {
            throw new IOException("Snapshot checksum mismatch");
        }

        try (DataInputStream in = new DataInputStream(
                new ByteArrayInputStream(fileBytes, 0, bodyLength))) {

            if (in.readInt() != MAGIC) {
                throw new IOException("Invalid snapshot signature");
            }

            int version = in.readInt();

            if (version != VERSION && version != LEGACY_VERSION) {
                throw new IOException(
                        "Unsupported snapshot version: " + version);
            }

            long lastWalSequenceNumber = version >= 2
                    ? in.readLong()
                    : 0L;

            if (lastWalSequenceNumber < 0) {
                throw new IOException("Invalid WAL sequence number");
            }

            int count = in.readInt();

            if (count < 0 || count > MAX_ENTRIES) {
                throw new IOException("Invalid snapshot entry count");
            }

            Map<String, Entry> entries = new LinkedHashMap<>();

            for (int i = 0; i < count; i++) {
                String key = readString(in);
                long expiration = in.readLong();

                if (expiration < 0) {
                    throw new IOException(
                            "Invalid expiration timestamp");
                }

                Value value = readValue(in);

                if (entries.put(key, new Entry(value, expiration)) != null) {
                    throw new IOException("Duplicate snapshot key: " + key);
                }
            }

            int lruCount = in.readInt();

            if (lruCount != count) {
                throw new IOException(
                        "Snapshot LRU count does not match entry count");
            }

            List<String> accessOrder = new ArrayList<>(lruCount);
            Set<String> seen = new HashSet<>();

            for (int i = 0; i < lruCount; i++) {
                String key = readString(in);

                if (!entries.containsKey(key) || !seen.add(key)) {
                    throw new IOException("Invalid snapshot LRU entry");
                }

                accessOrder.add(key);
            }

            if (in.available() != 0) {
                throw new IOException("Unexpected trailing snapshot data");
            }

            return new SnapshotData(
                    entries,
                    accessOrder,
                    lastWalSequenceNumber
            );

        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new IOException("Invalid snapshot contents", e);
        }
    }

    private static void writeValue(DataOutputStream out, Value value)
            throws IOException {

        if (value instanceof StringValue stringValue) {
            out.writeByte(STRING);
            writeString(out, stringValue.getValue());

        } else if (value instanceof ListValue listValue) {
            out.writeByte(LIST);

            List<String> values = listValue.range(0, -1);
            out.writeInt(values.size());

            for (String item : values) {
                writeString(out, item);
            }

        } else if (value instanceof SetValue setValue) {
            out.writeByte(SET);

            Set<String> values = setValue.members();
            out.writeInt(values.size());

            for (String item : values) {
                writeString(out, item);
            }

        } else if (value instanceof HashValue hashValue) {
            out.writeByte(HASH);

            Map<String, String> values = hashValue.entries();
            out.writeInt(values.size());

            for (Map.Entry<String, String> item : values.entrySet()) {
                writeString(out, item.getKey());
                writeString(out, item.getValue());
            }

        } else {
            throw new IOException(
                    "Unsupported snapshot value type: "
                            + value.getClass().getName());
        }
    }

    private static Value readValue(DataInputStream in)
            throws IOException {

        byte type = in.readByte();

        switch (type) {
            case STRING:
                return new StringValue(readString(in));

            case LIST: {
                int count = readCollectionCount(in);
                ListValue value = new ListValue();

                for (int i = 0; i < count; i++) {
                    value.addLast(readString(in));
                }

                return value;
            }

            case SET: {
                int count = readCollectionCount(in);
                SetValue value = new SetValue();

                for (int i = 0; i < count; i++) {
                    if (!value.add(readString(in))) {
                        throw new IOException(
                                "Duplicate member in snapshot set");
                    }
                }

                return value;
            }

            case HASH: {
                int count = readCollectionCount(in);
                HashValue value = new HashValue();

                for (int i = 0; i < count; i++) {
                    String field = readString(in);
                    String fieldValue = readString(in);

                    if (!value.put(field, fieldValue)) {
                        throw new IOException(
                                "Duplicate field in snapshot hash");
                    }
                }

                return value;
            }

            default:
                throw new IOException(
                        "Unknown snapshot value type: " + type);
        }
    }

    private static int readCollectionCount(DataInputStream in)
            throws IOException {

        int count = in.readInt();

        if (count < 0 || count > MAX_COLLECTION_SIZE) {
            throw new IOException("Invalid collection size");
        }

        return count;
    }

    private static void writeString(DataOutputStream out, String value)
            throws IOException {

        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);

        if (bytes.length > MAX_STRING_BYTES) {
            throw new IOException("Snapshot string exceeds maximum size");
        }

        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readString(DataInputStream in)
            throws IOException {

        int length = in.readInt();

        if (length < 0 || length > MAX_STRING_BYTES
                || length > in.available()) {
            throw new IOException("Invalid snapshot string length");
        }

        byte[] bytes = new byte[length];
        in.readFully(bytes);

        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void validateAccessOrder(
            Map<String, Entry> entries,
            List<String> accessOrder) throws IOException {

        if (entries.size() > MAX_ENTRIES
                || accessOrder.size() != entries.size()) {
            throw new IOException("Invalid snapshot structure");
        }

        Set<String> seen = new HashSet<>();

        for (String key : accessOrder) {
            if (key == null || !entries.containsKey(key)
                    || !seen.add(key)) {
                throw new IOException("Invalid snapshot access order");
            }
        }
    }
}
