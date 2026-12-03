package com.example.checkout.application;

import com.example.checkout.domain.PricedCart;
import java.time.Instant;

/**
 * Цена заказа: корзина с ценой по одному её снимку и момент оформления, на дату которого по Москве проверен
 * закреплённый промокод.
 */
public record OrderQuote(PricedCart priced, Instant at) {
}
