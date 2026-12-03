package com.example.checkout.domain;

import java.util.Optional;

/**
 * Корзина с ценой: снимок корзины, закреплённый промокод с его применимостью (пусто, если промокод не закреплён),
 * скидка и сумма к оплате.
 */
public record PricedCart(CartSnapshot cart, Optional<PromoCheck> promo, Money discount, Money total) {
}
