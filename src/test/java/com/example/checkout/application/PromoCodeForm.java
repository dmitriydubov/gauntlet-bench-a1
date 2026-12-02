package com.example.checkout.application;

/**
 * A request to create a promo code for the tests: the example of the specification, field by field, so that a test
 * changes only the fields it is about.
 */
final class PromoCodeForm {

    RequestField<String> code = RequestField.of("summer10");
    RequestField<String> type = RequestField.of("PERCENT");
    RequestField<String> value = RequestField.of("10");
    RequestField<String> validFrom = RequestField.of("2027-06-01");
    RequestField<String> validTo = RequestField.of("2027-08-31");
    RequestField<Integer> usageLimit = RequestField.of(100);
    RequestField<String> minOrderAmount = RequestField.of("1000");
    RequestField<Boolean> active = RequestField.of(Boolean.TRUE);

    PromoCodeDraft draft() {
        return new PromoCodeDraft(code, type, value, validFrom, validTo, usageLimit, minOrderAmount, active);
    }
}
