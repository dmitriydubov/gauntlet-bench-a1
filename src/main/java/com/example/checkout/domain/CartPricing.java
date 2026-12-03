package com.example.checkout.domain;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Цена корзины по её снимку: применимость закреплённого промокода, скидка и сумма к оплате. Все суммы берутся из
 * одного снимка, применимость — на одну дату. Закреплённый промокод, который перестал быть применим, остаётся в цене
 * с причиной, а скидка по нему — 0.00.
 */
public final class CartPricing {

    private CartPricing() {
    }

    /**
     * @param promo промокод закреплённого кода из справочника; пусто, если такого промокода в справочнике нет
     * @param today дата запроса по Москве
     */
    public static PricedCart price(CartSnapshot cart, Optional<PromoCode> promo, LocalDate today) {
        Optional<PromoCheck> pinned = cart.promoCode()
                .map(code -> new PromoCheck(code, PromoReason.first(promo, today, cart.eligibleSubtotal())));
        Money discount = pinned.filter(check -> check.reason().isEmpty()).flatMap(check -> promo)
                .map(applicable -> PromoDiscount.of(applicable, cart.subtotal(), cart.eligibleSubtotal()))
                .orElse(Money.ZERO);
        return new PricedCart(cart, pinned, discount, cart.subtotal().minus(discount));
    }
}
