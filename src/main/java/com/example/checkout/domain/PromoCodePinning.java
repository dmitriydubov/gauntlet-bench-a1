package com.example.checkout.domain;

import java.util.Optional;

/**
 * Итог попытки закрепить промокод за корзиной: снимок корзины после попытки и причина отказа, пустая, если промокод
 * закреплён.
 */
public record PromoCodePinning(CartSnapshot cart, Optional<PromoReason> refusal) {
}
