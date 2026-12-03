package com.example.checkout.adapter.memory;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Записи в памяти, не больше одной на ключ; живут, пока жив процесс. Из нескольких одновременных добавлений с одним
 * ключом успешно ровно одно, замены одной записи идут по одной.
 */
public class InMemoryUniqueStore<T> {

    private final Map<String, T> items = new ConcurrentHashMap<>();
    private final Function<T, String> key;

    protected InMemoryUniqueStore(Function<T, String> key) {
        this.key = key;
    }

    /**
     * Добавляет новую запись; {@code false}, если запись с её ключом уже есть, и тогда ничего не меняется.
     */
    public boolean add(T item) {
        return items.putIfAbsent(key.apply(item), item) == null;
    }

    public Optional<T> find(String itemKey) {
        return Optional.ofNullable(items.get(itemKey));
    }

    /**
     * Заменяет запись результатом изменения атомарно: {@link ConcurrentHashMap#computeIfPresent} держит запись, пока
     * идёт изменение, и не меняет её, если изменение бросило исключение.
     *
     * @return новая запись; пусто, если записи с этим ключом нет
     */
    public Optional<T> update(String itemKey, UnaryOperator<T> change) {
        return Optional.ofNullable(items.computeIfPresent(itemKey, (found, item) -> change.apply(item)));
    }
}
