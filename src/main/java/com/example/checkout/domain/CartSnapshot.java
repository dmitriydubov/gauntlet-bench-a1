package com.example.checkout.domain;

import java.util.List;
import java.util.Optional;

/**
 * Корзина в один момент: строки, сумма, сумма без акционных товаров и закреплённый код промокода, взятые под одним
 * замком корзины. Снимок не меняется вместе с корзиной.
 */
public record CartSnapshot(String id, List<CartLine> lines, Money subtotal, Money eligibleSubtotal,
        Optional<String> promoCode) {
}
