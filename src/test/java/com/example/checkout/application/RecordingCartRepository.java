package com.example.checkout.application;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartSnapshot;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Хранилище корзин для тестов: хранит корзины в памяти и записывает снимок каждой сохранённой корзины, чтобы тест
 * видел, что изменение дошло до хранилища.
 */
final class RecordingCartRepository implements CartRepository {

    private final CartRepository carts = new InMemoryCartRepository();
    private final List<CartSnapshot> saved = new CopyOnWriteArrayList<>();

    List<CartSnapshot> saved() {
        return List.copyOf(saved);
    }

    @Override
    public void save(Cart cart) {
        saved.add(cart.snapshot());
        carts.save(cart);
    }

    @Override
    public Optional<Cart> find(String id) {
        return carts.find(id);
    }
}
