package com.example.checkout.application;

import com.example.checkout.adapter.memory.InMemoryOrderRepository;
import com.example.checkout.domain.Order;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Хранилище заказов для тестов: хранит заказы в памяти и записывает каждый сохранённый заказ, чтобы тест видел,
 * сколько заказов оформлено и какие.
 */
final class RecordingOrderRepository implements OrderRepository {

    private final OrderRepository orders = new InMemoryOrderRepository();
    private final List<Order> saved = new CopyOnWriteArrayList<>();

    List<Order> saved() {
        return List.copyOf(saved);
    }

    @Override
    public void save(Order order) {
        saved.add(order);
        orders.save(order);
    }

    @Override
    public Optional<Order> find(String id) {
        return orders.find(id);
    }
}
