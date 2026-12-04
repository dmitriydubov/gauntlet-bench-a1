package com.example.checkout.application;

import com.example.checkout.domain.Order;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Оформление заказа с ключом повтора. Ключ занимает первый запрос; запрос с тем же ключом и той же корзиной ждёт
 * его исхода и получает тот же заказ или тот же отказ, а запрос с другой корзиной сразу получает 409
 * {@code IDEMPOTENCY_CONFLICT}. Ключ остаётся за созданным заказом, пока жив процесс; отказ освобождает ключ раньше,
 * чем ожидающие узнают исход, поэтому следующий запрос оформляется заново. Без ключа каждый запрос оформляет новый
 * заказ.
 */
public final class IdempotentOrders {

    private static final String CONFLICT = "IDEMPOTENCY_CONFLICT";

    private final OrderService orders;
    private final IdempotencyKeyRepository keys;

    public IdempotentOrders(OrderService orders, IdempotencyKeyRepository keys) {
        this.orders = orders;
        this.keys = keys;
    }

    /**
     * Оформляет заказ корзины или отдаёт заказ, уже оформленный по этому ключу. Неверный ключ — 400 с полем
     * {@code idempotencyKey} раньше проверки, занят ли ключ, и раньше поиска корзины; занятый ключ проверяется
     * раньше корзины.
     */
    public PlacedOrder place(String cartId, RequestField<String> key) {
        return IdempotencyKey.of(key).map(valid -> placeOnce(cartId, valid))
                .orElseGet(() -> new PlacedOrder(orders.place(cartId), Placement.CREATED));
    }

    private PlacedOrder placeOnce(String cartId, String key) {
        OrderReservation reservation = new OrderReservation(cartId, new CompletableFuture<>());
        Optional<OrderReservation> earlier = keys.reserve(key, reservation);
        if (earlier.isPresent()) {
            return repeat(earlier.get(), cartId, key);
        }
        return new PlacedOrder(placeReserved(key, reservation), Placement.CREATED);
    }

    private static PlacedOrder repeat(OrderReservation earlier, String cartId, String key) {
        if (!earlier.cartId().equals(cartId)) {
            throw CheckoutException.conflict(CONFLICT, key);
        }
        return new PlacedOrder(awaited(earlier.order()), Placement.REPEATED);
    }

    /**
     * Оформляет заказ по занятому ключу. Исход завершается при любом выходе: заказом, отказом или, если вылетела
     * ошибка программы, исключением о ней, — чтобы ожидающие не висели; при неудаче ключ освобождается до этого.
     */
    private Order placeReserved(String key, OrderReservation reservation) {
        CompletableFuture<Order> outcome = reservation.order();
        try {
            Order order = orders.place(reservation.cartId());
            outcome.complete(order);
            return order;
        } catch (CheckoutException refusal) {
            abandon(key, reservation, refusal);
            throw refusal;
        } finally {
            if (!outcome.isDone()) {
                abandon(key, reservation, new IllegalStateException("placing the order failed"));
            }
        }
    }

    private void abandon(String key, OrderReservation reservation, RuntimeException failure) {
        keys.release(key, reservation);
        reservation.order().completeExceptionally(failure);
    }

    private static Order awaited(CompletableFuture<Order> order) {
        try {
            return order.join();
        } catch (CompletionException failure) {
            throw unwrapped(failure);
        }
    }

    /**
     * Отказ первого запроса доходит до ожидающего тем же отказом. Ошибка программы у первого запроса выходит как
     * {@link CompletionException}, причина которого — исключение о неудачном оформлении, а не исходная ошибка.
     */
    private static RuntimeException unwrapped(CompletionException failure) {
        return failure.getCause() instanceof CheckoutException refused ? refused : failure;
    }
}
