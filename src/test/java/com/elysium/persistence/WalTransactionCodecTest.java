
package com.elysium.persistence;

import com.elysium.model.HashValue;
import com.elysium.model.ListValue;
import com.elysium.model.SetValue;
import com.elysium.model.StringValue;
import com.elysium.storage.Entry;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WalTransactionCodecTest {

    @Test
    void shouldRoundTripAllValueTypesAndOperations() throws Exception {

        ListValue list = new ListValue();
        list.addLast("first");
        list.addLast("second");

        SetValue set = new SetValue();
        set.add("red");
        set.add("blue");

        HashValue hash = new HashValue();
        hash.put("name", "Elysium");
        hash.put("version", "1");

        WalTransaction transaction = new WalTransaction(List.of(
                WalTransaction.put(
                        "string-key",
                        new Entry(new StringValue("hello"), 0)
                ),
                WalTransaction.put(
                        "list-key",
                        new Entry(list, 123456789L)
                ),
                WalTransaction.put(
                        "set-key",
                        new Entry(set)
                ),
                WalTransaction.put(
                        "hash-key",
                        new Entry(hash)
                ),
                WalTransaction.delete("old-key"),
                WalTransaction.access("recent-key")
        ));

        byte[] encoded = WalTransactionCodec.encode(transaction);
        WalTransaction decoded = WalTransactionCodec.decode(encoded);

        assertEquals(6, decoded.getOperations().size());

        assertEquals(
                WalOperation.PUT,
                decoded.getOperations().get(0).getType()
        );

        Entry stringEntry =
                decoded.getOperations().get(0).getEntry();

        assertEquals(
                "hello",
                ((StringValue) stringEntry.getValue()).getValue()
        );

        Entry listEntry =
                decoded.getOperations().get(1).getEntry();

        assertEquals(
                List.of("first", "second"),
                ((ListValue) listEntry.getValue()).range(0, -1)
        );

        assertEquals(
                123456789L,
                listEntry.getExpiresAtMillis()
        );

        Entry setEntry =
                decoded.getOperations().get(2).getEntry();

        assertEquals(
                set.members(),
                ((SetValue) setEntry.getValue()).members()
        );

        Entry hashEntry =
                decoded.getOperations().get(3).getEntry();

        assertEquals(
                hash.entries(),
                ((HashValue) hashEntry.getValue()).entries()
        );

        assertEquals(
                WalOperation.DELETE,
                decoded.getOperations().get(4).getType()
        );

        assertEquals(
                "old-key",
                decoded.getOperations().get(4).getKey()
        );

        assertEquals(
                WalOperation.ACCESS,
                decoded.getOperations().get(5).getType()
        );

        assertEquals(
                "recent-key",
                decoded.getOperations().get(5).getKey()
        );
    }

    @Test
    void shouldPreserveOperationOrder() throws Exception {

        WalTransaction transaction = new WalTransaction(List.of(
                WalTransaction.delete("key"),
                WalTransaction.put(
                        "key",
                        new Entry(new StringValue("new"))
                ),
                WalTransaction.access("key")
        ));

        WalTransaction decoded = WalTransactionCodec.decode(
                WalTransactionCodec.encode(transaction)
        );

        assertEquals(
                List.of(
                        WalOperation.DELETE,
                        WalOperation.PUT,
                        WalOperation.ACCESS
                ),
                decoded.getOperations().stream()
                        .map(WalTransaction.Operation::getType)
                        .toList()
        );
    }

    @Test
    void shouldDefensivelyCopyPutEntry() {

        ListValue original = new ListValue();
        original.addLast("before");

        WalTransaction.Operation operation =
                WalTransaction.put("list", new Entry(original));

        original.addLast("after");

        ListValue stored = (ListValue)
                operation.getEntry().getValue();

        assertEquals(
                List.of("before"),
                stored.range(0, -1)
        );
    }

    @Test
    void shouldRejectNullTransaction() {

        assertThrows(
                IllegalArgumentException.class,
                () -> WalTransactionCodec.encode(null)
        );
    }

    @Test
    void shouldRejectEmptyTransaction() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new WalTransaction(List.of())
        );
    }

    @Test
    void shouldRejectUnsupportedPayloadVersion() {

        byte[] payload = new byte[] {
                0, 0, 0, 2,
                0, 0, 0, 1
        };

        assertThrows(
                IOException.class,
                () -> WalTransactionCodec.decode(payload)
        );
    }

    @Test
    void shouldRejectUnknownOperationCode() throws Exception {

        byte[] payload;

        try (ByteArrayOutputStream buffer =
                     new ByteArrayOutputStream();
             DataOutputStream out =
                     new DataOutputStream(buffer)) {

            out.writeInt(1);
            out.writeInt(1);
            out.writeByte(99);
            out.writeInt(1);
            out.writeByte('k');

            payload = buffer.toByteArray();
        }

        assertThrows(
                IOException.class,
                () -> WalTransactionCodec.decode(payload)
        );
    }

    @Test
    void shouldRejectTrailingPayloadBytes() throws Exception {

        byte[] valid = WalTransactionCodec.encode(
                new WalTransaction(List.of(
                        WalTransaction.delete("key")
                ))
        );

        byte[] malformed = java.util.Arrays.copyOf(
                valid,
                valid.length + 1
        );

        assertThrows(
                IOException.class,
                () -> WalTransactionCodec.decode(malformed)
        );
    }

    @Test
    void shouldRejectNegativeExpiration() throws Exception {

        byte[] payload;

        try (ByteArrayOutputStream buffer =
                     new ByteArrayOutputStream();
             DataOutputStream out =
                     new DataOutputStream(buffer)) {

            out.writeInt(1);
            out.writeInt(1);
            out.writeByte(WalOperation.PUT.getCode());

            out.writeInt(1);
            out.writeByte('k');

            out.writeLong(-1L);

            payload = buffer.toByteArray();
        }

        assertThrows(
                IOException.class,
                () -> WalTransactionCodec.decode(payload)
        );
    }
}
