package com.elysium.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public final class ListValue implements Value {

    private final Deque<String> values = new ArrayDeque<>();

    public synchronized void addFirst(String value) {
        values.addFirst(Objects.requireNonNull(value));
    }

    public synchronized void addLast(String value) {
        values.addLast(Objects.requireNonNull(value));
    }

    public synchronized String removeFirst() {
        return values.pollFirst();
    }

    public synchronized String removeLast() {
        return values.pollLast();
    }

    public synchronized List<String> range(int start, int stop) {
        List<String> snapshot = new ArrayList<>(values);

        int size = snapshot.size();

        if (start < 0) start = size + start;
        if (stop < 0) stop = size + stop;

        start = Math.max(0, start);
        stop = Math.min(size - 1, stop);

        if (start >= size || start > stop) {
            return List.of();
        }

        return List.copyOf(snapshot.subList(start, stop + 1));
    }

    public synchronized int size() {
        return values.size();
    }
    @Override
    public synchronized long estimatedMemoryBytes() {
        long total = 0;

        for (String value : values) {
            total = Math.addExact(
                    total,
                    value.getBytes(
                            java.nio.charset.StandardCharsets.UTF_8).length
            );
        }

        return total;
    }
}