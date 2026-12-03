package com.example.checkout.application;

/**
 * A request to create a promo code, field by field, before any rule is checked.
 */
public record PromoCodeDraft(RequestField<String> code, RequestField<String> type, RequestField<String> value,
        RequestField<String> validFrom, RequestField<String> validTo, RequestField<Integer> usageLimit,
        RequestField<String> minOrderAmount, RequestField<Boolean> active) {
}
