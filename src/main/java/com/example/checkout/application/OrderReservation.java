package com.example.checkout.application;

import com.example.checkout.domain.Order;
import java.util.concurrent.CompletableFuture;

/**
 * Оформление заказа, которое заняло ключ повтора: корзина запроса и исход оформления. Исход завершается заказом,
 * отказом или, при ошибке программы, исключением о неудачном оформлении; повторы с тем же ключом ждут его. Два
 * оформления одной корзины — разные оформления.
 */
public record OrderReservation(String cartId, CompletableFuture<Order> order) {
}
