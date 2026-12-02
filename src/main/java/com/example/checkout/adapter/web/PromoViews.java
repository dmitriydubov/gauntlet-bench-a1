package com.example.checkout.adapter.web;

import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoReason;
import java.util.Optional;

/**
 * The JSON shapes of promo codes. The value is text: a whole number for a percentage, an amount with kopecks for a
 * fixed discount; dates are {@code YYYY-MM-DD}; an empty reason is written as {@code null}.
 */
final class PromoViews {

    private PromoViews() {
    }

    record PromoCodeView(String code, String type, String value, String validFrom, String validTo, int usageLimit,
            int usedCount, String minOrderAmount, boolean active) {
    }

    record PromoCheckView(String code, boolean applicable, Optional<PromoReason> reason) {
    }

    static PromoCodeView promoCode(PromoCode promo) {
        return new PromoCodeView(promo.code(), promo.type().name(), promo.value().toPlainString(),
                promo.validFrom().toString(), promo.validTo().toString(), promo.usageLimit(), promo.usedCount(),
                promo.minOrderAmount().toString(), promo.active());
    }

    static PromoCheckView promoCheck(PromoCheck check) {
        return new PromoCheckView(check.code(), check.reason().isEmpty(), check.reason());
    }
}
