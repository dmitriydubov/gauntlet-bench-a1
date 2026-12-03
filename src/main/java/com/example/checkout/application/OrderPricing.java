package com.example.checkout.application;

import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.PromoCalendar;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoReason;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Цена заказа по одному снимку корзины тем же расчётом скидки, что у ответа корзины. Часы читаются один раз: из
 * этого момента берутся и время заказа, и дата по Москве, на которую проверяется закреплённый промокод.
 */
public final class OrderPricing {

    private static final String EMPTY_CART = "EMPTY_CART";

    private final CartRepository carts;
    private final CartPrices prices;
    private final Clock clock;

    public OrderPricing(CartRepository carts, CartPrices prices, Clock clock) {
        this.carts = carts;
        this.prices = prices;
        this.clock = clock;
    }

    /**
     * Цена заказа корзины на текущий момент. Отказы по порядку: нет корзины — 404, корзина пуста — 422
     * {@code EMPTY_CART} с id корзины, закреплённый промокод не применим — 422 {@code PROMO_NOT_APPLICABLE} с первой
     * причиной.
     */
    public OrderQuote quote(String cartId) {
        Instant now = clock.instant();
        CartSnapshot cart = carts.find(cartId).orElseThrow(() -> CheckoutException.notFound("cart", cartId))
                .snapshot();
        if (cart.lines().isEmpty()) {
            throw CheckoutException.unprocessable(EMPTY_CART, cartId);
        }
        PricedCart priced = prices.price(cart, PromoCalendar.dateOf(now));
        Optional<PromoReason> refusal = priced.promo().flatMap(PromoCheck::reason);
        if (refusal.isPresent()) {
            throw CheckoutException.promoNotApplicable(refusal.get());
        }
        return new OrderQuote(priced, now);
    }
}
