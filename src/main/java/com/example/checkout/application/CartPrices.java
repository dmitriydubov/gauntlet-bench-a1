package com.example.checkout.application;

import com.example.checkout.domain.CartPricing;
import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.PromoCalendar;
import java.time.Clock;

/**
 * Цена корзины на дату запроса. Промокод закреплённого кода читается из справочника при каждом расчёте, поэтому
 * его срок, активность и число использований всегда текущие.
 */
public final class CartPrices {

    private final PromoCodeService promoCodes;
    private final Clock clock;

    public CartPrices(PromoCodeService promoCodes, Clock clock) {
        this.promoCodes = promoCodes;
        this.clock = clock;
    }

    public PricedCart price(CartSnapshot cart) {
        return CartPricing.price(cart, cart.promoCode().flatMap(promoCodes::find), PromoCalendar.today(clock));
    }
}
