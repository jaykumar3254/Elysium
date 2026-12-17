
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
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Encodes and decodes WAL transaction payloads.
 *
 * The outer WalWriter record provides framing and checksum protection.
 */
public final class WalTransactionCodec {

    private static final int FORMAT_VERSION = 1;

    private static final byte STRING = 1;
    private static final byte LIST = 2;
    private static final byte SET = 3;
    private static final byte HASH = 4;

    private static final int MAX_OPERATIONS = 1_000_000;
    private static final int MAX_COLLECTION_SIZE = 1_000_000;
    private static final int MAX_STRING_BYTES = 64 * 1024 * 1024;
    private static final int MAX_PAYLOAD_BYTES = 64 * 1024 * 1024;

    private WalTransactionCodec() {
    }

    /**
     * Encodes one transaction into a binary payload.
     */
    public static byte[] encode(WalTransaction transaction)
            throws IOException {

        if (transaction == null) {
            throw new IllegalArgumentException(
                    "Transaction cannot be null"
            );
        }

        List<WalTransaction.Operation> operations =
                transaction.getOperations();

        if (operations.isEmpty()
                || operations.size() > MAX_OPERATIONS) {
            throw new IOException("Invalid WAL operation count");
        }

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        try (DataOutputStream out = new DataOutputStream(buffer)) {

            out.writeInt(FORMAT_VERSION);
            out.writeInt(operations.size());

            for (WalTransaction.Operation operation : operations) {
                writeOperation(out, operation);

                if (buffer.size() > MAX_PAYLOAD_BYTES) {
                    throw new IOException(
                            "WAL transaction exceeds maximum payload size"
                    );
                }
            }
        }

        byte[] result = buffer.toByteArray();

        if (result.length > MAX_PAYLOAD_BYTES) {
            throw new IOException(
                    "WAL transaction exceeds maximum payload size"
            );
        }

        return result;
    }

    /**
     * Decodes and validates a complete transaction payload.
     */
    public static WalTransaction decode(byte[] payload)
            throws IOException {

        if (payload == null) {
            throw new IllegalArgumentException(
                    "WAL payload cannot be null"
            );
        }

        if (payload.length > MAX_PAYLOAD_BYTES) {
            throw new IOException("WAL payload exceeds maximum size");
        }

        try (DataInputStream in = new DataInputStream(
                new ByteArrayInputStream(payload))) {

            int version = in.readInt();

            if (version != FORMAT_VERSION) {
                throw new IOException(
                        "Unsupported WAL transaction format: " + version
                );
            }

            int count = in.readInt();

            if (count <= 0 || count > MAX_OPERATIONS) {
                throw new IOException(
                        "Invalid WAL transaction operation count"
                );
            }

            List<WalTransaction.Operation> operations =
                    new ArrayList<>(count);

            for (int i = 0; i < count; i++) {
                operations.add(readOperation(in));
            }

            if (in.available() != 0) {
                throw new IOException(
                        "Unexpected trailing WAL transaction data"
                );
            }

            return new WalTransaction(operations);

        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new IOException(
                    "Invalid WAL transaction contents",
                    e
            );
        }
    }

    private static void writeOperation(
            DataOutputStream out,
            WalTransaction.Operation operation
    ) throws IOException {

        out.writeByte(operation.getType().getCode());
        writeString(out, operation.getKey());

        switch (operation.getType()) {

            case PUT -> {
                Entry entry = operation.getEntry();

                if (entry == null) {
                    throw new IOException(
                            "PUT operation has no entry"
                    );
                }

                out.writeLong(entry.getExpiresAtMillis());
                writeValue(out, entry.getValue());
            }

            case DELETE, ACCESS -> {
                // The key is the complete payload for these operations.
            }
        }
    }

    private static WalTransaction.Operation readOperation(
            DataInputStream in
    ) throws IOException {

        byte code = in.readByte();
        String key = readString(in);

        WalOperation operation;

        try {
            operation = WalOperation.fromCode(code);
        } catch (IllegalArgumentException e) {
            throw new IOException(
                    "Unknown WAL operation",
                    e
            );
        }

        return switch (operation) {

            case PUT -> {
                long expiration = in.readLong();

                if (expiration < 0) {
                    throw new IOException(
                            "Invalid WAL expiration timestamp"
                    );
                }

                Value value = readValue(in);

                yield WalTransaction.put(
                        key,
                        new Entry(value, expiration)
                );
            }

            case DELETE -> WalTransaction.delete(key);

            case ACCESS -> WalTransaction.access(key);
        };
    }

    private static void writeValue(
            DataOutputStream out,
            Value value
    ) throws IOException {

        if (value instanceof StringValue stringValue) {
            out.writeByte(STRING);
            writeString(out, stringValue.getValue());

        } else if (value instanceof ListValue listValue) {
            out.writeByte(LIST);

            List<String> values = listValue.range(0, -1);
            validateCollectionSize(values.size());

            out.writeInt(values.size());

            for (String item : values) {
                writeString(out, item);
            }

        } else if (value instanceof SetValue setValue) {
            out.writeByte(SET);

            Set<String> values = setValue.members();
            validateCollectionSize(values.size());

            out.writeInt(values.size());

            for (String item : values) {
                writeString(out, item);
            }

        } else if (value instanceof HashValue hashValue) {
            out.writeByte(HASH);

            Map<String, String> values = hashValue.entries();
            validateCollectionSize(values.size());

            out.writeInt(values.size());

            for (Map.Entry<String, String> item : values.entrySet()) {
                writeString(out, item.getKey());
                writeString(out, item.getValue());
            }

        } else {
            throw new IOException(
                    "Unsupported WAL value type: "
                            + value.getClass().getName()
            );
        }
    }

    private static Value readValue(DataInputStream in)
            throws IOException {

        byte type = in.readByte();

        return switch (type) {

            case STRING -> new StringValue(readString(in));

            case LIST -> {
                int count = readCollectionSize(in);
                ListValue value = new ListValue();

                for (int i = 0; i < count; i++) {
                    value.addLast(readString(in));
                }

                yield value;
            }

            case SET -> {
                int count = readCollectionSize(in);
                SetValue value = new SetValue();

                for (int i = 0; i < count; i++) {
                    if (!value.add(readString(in))) {
                        throw new IOException(
                                "Duplicate member in WAL set"
                        );
                    }
                }

                yield value;
            }

            case HASH -> {
                int count = readCollectionSize(in);
                HashValue value = new HashValue();

                for (int i = 0; i < count; i++) {
                    String field = readString(in);
                    String fieldValue = readString(in);

                    if (!value.put(field, fieldValue)) {
                        throw new IOException(
                                "Duplicate field in WAL hash"
                        );
                    }
                }

                yield value;
            }

            default -> throw new IOException(
                    "Unknown WAL value type: " + type
            );
        };
    }

    private static void writeString(
            DataOutputStream out,
            String value
    ) throws IOException {

        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);

        if (bytes.length > MAX_STRING_BYTES) {
            throw new IOException(
                    "WAL string exceeds maximum size"
            );
        }

        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readString(DataInputStream in)
            throws IOException {

        int length = in.readInt();

        if (length < 0
                || length > MAX_STRING_BYTES
                || length > in.available()) {
            throw new IOException("Invalid WAL string length");
        }

        byte[] bytes = new byte[length];
        in.readFully(bytes);

        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();

        } catch (CharacterCodingException e) {
            throw new IOException(
                    "Invalid UTF-8 in WAL string",
                    e
            );
        }
    }

    private static int readCollectionSize(DataInputStream in)
            throws IOException {

        int count = in.readInt();

        if (count < 0 || count > MAX_COLLECTION_SIZE) {
            throw new IOException(
                    "Invalid WAL collection size"
            );
        }

        return count;
    }

    private static void validateCollectionSize(int size)
            throws IOException {

        if (size < 0 || size > MAX_COLLECTION_SIZE) {
            throw new IOException(
                    "WAL collection exceeds maximum size"
            );
        }
    }
}
