package com.example.checkout.adapter.web;

import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoReason;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.Optional;

/**
 * JSON-формы промокодов. Значение — текст: целое число у процента, сумма с копейками у фиксированной скидки; даты —
 * {@code ГГГГ-ММ-ДД}; пустая причина пишется как {@code null}.
 */
final class PromoViews {

    private PromoViews() {
    }

    record PromoCodeView(String code, String type, String value, String validFrom, String validTo, int usageLimit,
            int usedCount, String minOrderAmount, boolean active) {
    }

    /**
     * Применимость промокода: ответ проверки и {@code promo} в корзине. Порядок ключей задан явно.
     */
    @JsonPropertyOrder({"code", "applicable", "reason"})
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
