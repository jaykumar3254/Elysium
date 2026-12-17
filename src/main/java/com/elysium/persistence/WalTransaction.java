
package com.elysium.persistence;

import com.elysium.model.HashValue;
import com.elysium.model.ListValue;
import com.elysium.model.SetValue;
import com.elysium.model.StringValue;
import com.elysium.model.Value;
import com.elysium.storage.Entry;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable collection of ordered state changes represented by one
 * WAL transaction.
 */
public final class WalTransaction {

    private final List<Operation> operations;

    public WalTransaction(List<Operation> operations) {
        Objects.requireNonNull(
                operations,
                "Operations cannot be null"
        );

        if (operations.isEmpty()) {
            throw new IllegalArgumentException(
                    "A WAL transaction must contain at least one operation"
            );
        }

        List<Operation> copy = new ArrayList<>(operations.size());

        for (Operation operation : operations) {
            copy.add(Objects.requireNonNull(
                    operation,
                    "Transaction operation cannot be null"
            ));
        }

        this.operations = List.copyOf(copy);
    }

    public List<Operation> getOperations() {
        return operations;
    }

    public static Operation put(String key, Entry entry) {
        return new Operation(
                WalOperation.PUT,
                key,
                Objects.requireNonNull(entry, "Entry cannot be null")
        );
    }

    public static Operation delete(String key) {
        return new Operation(WalOperation.DELETE, key, null);
    }

    public static Operation access(String key) {
        return new Operation(WalOperation.ACCESS, key, null);
    }

    public static final class Operation {

        private final WalOperation type;
        private final String key;
        private final Entry entry;

        private Operation(
                WalOperation type,
                String key,
                Entry entry
        ) {
            this.type = Objects.requireNonNull(
                    type,
                    "Operation type cannot be null"
            );

            this.key = Objects.requireNonNull(
                    key,
                    "Operation key cannot be null"
            );

            if (type == WalOperation.PUT && entry == null) {
                throw new IllegalArgumentException(
                        "PUT operation requires an entry"
                );
            }

            if (type != WalOperation.PUT && entry != null) {
                throw new IllegalArgumentException(
                        "Only PUT operations may contain an entry"
                );
            }

            this.entry = entry == null ? null : copyEntry(entry);
        }

        public WalOperation getType() {
            return type;
        }

        public String getKey() {
            return key;
        }

        public Entry getEntry() {
            return entry == null ? null : copyEntry(entry);
        }
    }

    private static Entry copyEntry(Entry entry) {
        Value value = entry.getValue();
        Value copy;

        if (value instanceof StringValue stringValue) {
            copy = new StringValue(stringValue.getValue());

        } else if (value instanceof ListValue listValue) {
            ListValue result = new ListValue();

            for (String item : listValue.range(0, -1)) {
                result.addLast(item);
            }

            copy = result;

        } else if (value instanceof SetValue setValue) {
            SetValue result = new SetValue();

            for (String member : setValue.members()) {
                result.add(member);
            }

            copy = result;

        } else if (value instanceof HashValue hashValue) {
            HashValue result = new HashValue();
            hashValue.entries().forEach(result::put);
            copy = result;

        } else {
            throw new IllegalArgumentException(
                    "Unsupported WAL value type: "
                            + value.getClass().getName()
            );
        }

        return new Entry(copy, entry.getExpiresAtMillis());
    }
}
