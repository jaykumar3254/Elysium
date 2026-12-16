
package com.elysium.persistence;

import com.elysium.model.HashValue;
import com.elysium.model.ListValue;
import com.elysium.model.SetValue;
import com.elysium.model.StringValue;
import com.elysium.storage.Entry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SnapshotManagerTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldRoundTripAllSupportedValueTypes() throws IOException {

        Map<String, Entry> entries = new LinkedHashMap<>();

        entries.put("name", new Entry(new StringValue("Elysium")));

        ListValue list = new ListValue();
        list.addLast("Java");
        list.addLast("Redis");
        entries.put("technologies", new Entry(list));

        SetValue set = new SetValue();
        set.add("backend");
        set.add("database");
        entries.put("tags", new Entry(set));

        HashValue hash = new HashValue();
        hash.put("language", "Java");
        hash.put("version", "17");
        entries.put("metadata", new Entry(hash));

        List<String> lruOrder =
                List.of("name", "technologies", "tags", "metadata");

        SnapshotData original = new SnapshotData(entries, lruOrder);
        Path file = tempDir.resolve("snapshot.ely");

        SnapshotManager.save(original, file);
        SnapshotData loaded = SnapshotManager.load(file);

        assertEquals(lruOrder, loaded.getAccessOrder());
        assertEquals(4, loaded.getEntries().size());

        assertEquals(
                "Elysium",
                ((StringValue) loaded.getEntries()
                        .get("name").getValue()).getValue());

        assertEquals(
                List.of("Java", "Redis"),
                ((ListValue) loaded.getEntries()
                        .get("technologies").getValue()).range(0, -1));

        assertEquals(
                set.members(),
                ((SetValue) loaded.getEntries()
                        .get("tags").getValue()).members());

        assertEquals(
                hash.entries(),
                ((HashValue) loaded.getEntries()
                        .get("metadata").getValue()).entries());
    }

    @Test
    void shouldPreserveExpirationTimestamp() throws IOException {

        long expiration = System.currentTimeMillis() + 60_000;

        SnapshotData original = new SnapshotData(
                Map.of("session", new Entry(
                        new StringValue("active"), expiration)),
                List.of("session"));

        Path file = tempDir.resolve("ttl.ely");

        SnapshotManager.save(original, file);
        SnapshotData loaded = SnapshotManager.load(file);

        assertEquals(
                expiration,
                loaded.getEntries()
                        .get("session").getExpiresAtMillis());
    }

    @Test
    void shouldSupportEmptySnapshot() throws IOException {

        SnapshotData original =
                new SnapshotData(Map.of(), List.of());

        Path file = tempDir.resolve("empty.ely");

        SnapshotManager.save(original, file);
        SnapshotData loaded = SnapshotManager.load(file);

        assertTrue(loaded.getEntries().isEmpty());
        assertTrue(loaded.getAccessOrder().isEmpty());
    }

    @Test
    void shouldRejectCorruptedSnapshotChecksum() throws IOException {

        SnapshotData original = new SnapshotData(
                Map.of("key", new Entry(new StringValue("value"))),
                List.of("key"));

        Path file = tempDir.resolve("corrupted.ely");

        SnapshotManager.save(original, file);

        byte[] bytes = Files.readAllBytes(file);
        bytes[8] ^= 0x01;
        Files.write(file, bytes);

        assertThrows(
                IOException.class,
                () -> SnapshotManager.load(file));
    }

    @Test
    void shouldRejectMissingSnapshot() {

        Path file = tempDir.resolve("missing.ely");

        assertThrows(
                IOException.class,
                () -> SnapshotManager.load(file));
    }

    @Test
    void shouldRejectInvalidAccessOrder() throws IOException {

        SnapshotData invalid = new SnapshotData(
                Map.of("key", new Entry(new StringValue("value"))),
                List.of("unknown"));

        Path file = tempDir.resolve("invalid-order.ely");

        assertThrows(
                IOException.class,
                () -> SnapshotManager.save(invalid, file));
    }

    @Test
    void shouldKeepSnapshotIndependentFromOriginalValues() {

        ListValue originalList = new ListValue();
        originalList.addLast("first");

        SnapshotData snapshot = new SnapshotData(
                Map.of("list", new Entry(originalList)),
                List.of("list"));

        originalList.addLast("second");

        ListValue snapshotList = (ListValue) snapshot.getEntries()
                .get("list").getValue();

        assertEquals(List.of("first"), snapshotList.range(0, -1));

        snapshotList.addLast("third");

        ListValue secondRead = (ListValue) snapshot.getEntries()
                .get("list").getValue();

        assertEquals(List.of("first"), secondRead.range(0, -1));
    }
    @Test
        void shouldHandleLargeSnapshot() throws IOException {

        int entryCount = 10_000;

        Map<String, Entry> entries = new LinkedHashMap<>();
        List<String> accessOrder = new ArrayList<>(entryCount);

        for (int i = 0; i < entryCount; i++) {
                String key = "key-" + i;
                String value = "value-" + i;

                entries.put(key, new Entry(new StringValue(value)));
                accessOrder.add(key);
        }

        SnapshotData original = new SnapshotData(entries, accessOrder);
        Path file = tempDir.resolve("large-snapshot.ely");

        SnapshotManager.save(original, file);

        SnapshotData loaded = SnapshotManager.load(file);

        assertEquals(entryCount, loaded.getEntries().size());
        assertEquals(entryCount, loaded.getAccessOrder().size());

        assertEquals(
                "value-0",
                ((StringValue) loaded.getEntries()
                        .get("key-0").getValue()).getValue());

        assertEquals(
                "value-5000",
                ((StringValue) loaded.getEntries()
                        .get("key-5000").getValue()).getValue());

        assertEquals(
                "value-9999",
                ((StringValue) loaded.getEntries()
                        .get("key-9999").getValue()).getValue());

        assertEquals("key-0", loaded.getAccessOrder().get(0));
        assertEquals("key-9999", loaded.getAccessOrder().get(entryCount - 1));

        assertTrue(Files.size(file) > 0);
        }
}
