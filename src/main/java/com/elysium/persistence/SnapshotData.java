
package com.elysium.persistence;

import com.elysium.model.HashValue;
import com.elysium.model.ListValue;
import com.elysium.model.SetValue;
import com.elysium.model.StringValue;
import com.elysium.model.Value;
import com.elysium.storage.Entry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class SnapshotData {

    private final Map<String, Entry> entries;
    private final List<String> accessOrder;
    private final long lastWalSequenceNumber;

    /**
     * Backward-compatible constructor.
     * Snapshots created without WAL metadata represent sequence zero.
     */
    public SnapshotData(
            Map<String, Entry> entries,
            List<String> accessOrder
    ) {
        this(entries, accessOrder, 0L);
    }

    public SnapshotData(
            Map<String, Entry> entries,
            List<String> accessOrder,
            long lastWalSequenceNumber
    ) {
        Objects.requireNonNull(entries, "Entries cannot be null");
        Objects.requireNonNull(accessOrder, "Access order cannot be null");

        if (lastWalSequenceNumber < 0) {
            throw new IllegalArgumentException(
                    "WAL sequence number cannot be negative"
            );
        }

        Map<String, Entry> copiedEntries = new LinkedHashMap<>();

        entries.forEach((key, entry) -> {
            Objects.requireNonNull(key, "Snapshot key cannot be null");
            Objects.requireNonNull(entry, "Snapshot entry cannot be null");
            copiedEntries.put(key, deepCopy(entry));
        });

        this.entries = Map.copyOf(copiedEntries);
        this.accessOrder = List.copyOf(accessOrder);
        this.lastWalSequenceNumber = lastWalSequenceNumber;
    }

    public Map<String, Entry> getEntries() {
        Map<String, Entry> copy = new LinkedHashMap<>();

        entries.forEach((key, entry) ->
                copy.put(key, deepCopy(entry)));

        return Map.copyOf(copy);
    }

    public List<String> getAccessOrder() {
        return accessOrder;
    }

    public long getLastWalSequenceNumber() {
        return lastWalSequenceNumber;
    }

    private static Entry deepCopy(Entry entry) {

        Value value = entry.getValue();
        Value copy;

        if (value instanceof StringValue stringValue) {
            copy = new StringValue(stringValue.getValue());

        } else if (value instanceof ListValue listValue) {
            ListValue result = new ListValue();
            listValue.range(0, -1).forEach(result::addLast);
            copy = result;

        } else if (value instanceof SetValue setValue) {
            SetValue result = new SetValue();
            setValue.members().forEach(result::add);
            copy = result;

        } else if (value instanceof HashValue hashValue) {
            HashValue result = new HashValue();
            hashValue.entries().forEach(result::put);
            copy = result;

        } else {
            throw new IllegalArgumentException(
                    "Unsupported snapshot value type: "
                            + value.getClass().getName()
            );
        }

        return new Entry(copy, entry.getExpiresAtMillis());
    }
}
