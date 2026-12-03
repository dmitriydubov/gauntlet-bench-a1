package com.example.checkout.adapter.memory;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Items in memory, at most one per key; they live as long as the process. Of several concurrent additions with one
 * key exactly one succeeds.
 */
public class InMemoryUniqueStore<T> {

    private final Map<String, T> items = new ConcurrentHashMap<>();
    private final Function<T, String> key;

    protected InMemoryUniqueStore(Function<T, String> key) {
        this.key = key;
    }

    /**
     * Adds a new item; {@code false} when an item with its key is already there (nothing changes then).
     */
    public boolean add(T item) {
        return items.putIfAbsent(key.apply(item), item) == null;
    }

    public Optional<T> find(String itemKey) {
        return Optional.ofNullable(items.get(itemKey));
    }
}
