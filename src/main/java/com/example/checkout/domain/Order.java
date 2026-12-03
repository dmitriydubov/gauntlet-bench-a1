package com.example.checkout.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Оформленный заказ: строки и сумма корзины на момент оформления, код промокода заказа (пусто, если заказ без
 * промокода), скидка и сумма к оплате. Скидка зафиксирована при оформлении и потом не пересчитывается;
 * {@code total} — {@code subtotal} минус {@code discount}.
 */
public record Order(String id, String cartId, List<CartLine> lines, Money subtotal, Optional<String> promoCode,
        Money discount, Money total, Instant createdAt) {

    public Order {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(cartId, "cartId");
        lines = List.copyOf(lines);
        Objects.requireNonNull(subtotal, "subtotal");
        Objects.requireNonNull(promoCode, "promoCode");
        Objects.requireNonNull(discount, "discount");
        Objects.requireNonNull(total, "total");
        Objects.requireNonNull(createdAt, "createdAt");
    }
}
