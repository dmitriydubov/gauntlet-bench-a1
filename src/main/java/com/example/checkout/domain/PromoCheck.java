package com.example.checkout.domain;

import java.util.Optional;

/**
 * Whether a promo code applies to a cart: the code as it was asked for, in upper case without spaces at the ends, and
 * the first reason it does not apply, empty when it does.
 */
public record PromoCheck(String code, Optional<PromoReason> reason) {
}
