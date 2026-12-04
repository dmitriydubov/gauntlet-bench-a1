package com.example.checkout.adapter.memory;

import com.example.checkout.application.IdempotencyKeyRepository;
import com.example.checkout.application.OrderReservation;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ключи повтора в памяти; живут, пока жив процесс, как и заказы, и не очищаются.
 */
public final class InMemoryIdempotencyKeyRepository implements IdempotencyKeyRepository {

    private final Map<String, OrderReservation> reservations = new ConcurrentHashMap<>();

    @Override
    public Optional<OrderReservation> reserve(String key, OrderReservation reservation) {
        return Optional.ofNullable(reservations.putIfAbsent(key, reservation));
    }

    @Override
    public void release(String key, OrderReservation reservation) {
        reservations.remove(key, reservation);
    }
}
