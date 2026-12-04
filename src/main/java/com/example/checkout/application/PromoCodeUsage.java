package com.example.checkout.application;

import com.example.checkout.domain.Money;
import com.example.checkout.domain.PromoCalendar;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoReason;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Засчёт использования промокода заказом. Проверка применимости и рост {@code usedCount} — одна атомарная замена
 * промокода в справочнике, поэтому одновременные заказы не превышают {@code usageLimit}: заказ, проигравший гонку
 * за последнее использование, получает отказ {@code USAGE_LIMIT_REACHED}. Засчитывается применимость, а не размер
 * скидки: применимый промокод со скидкой 0.00 тоже засчитывается.
 */
public final class PromoCodeUsage {

    private final PromoCodeRepository promoCodes;

    public PromoCodeUsage(PromoCodeRepository promoCodes) {
        this.promoCodes = promoCodes;
    }

    /**
     * Засчитывает использование закреплённого промокода заказа; заказ без промокода ничего не засчитывает. Промокод
     * проверяется заново по его последней версии на дату момента заказа по Москве. Не применим — 422
     * {@code PROMO_NOT_APPLICABLE} с первой причиной, и справочник не меняется.
     */
    public void count(OrderQuote quote) {
        Money eligibleSubtotal = quote.priced().cart().eligibleSubtotal();
        LocalDate today = PromoCalendar.dateOf(quote.at());
        quote.priced().promo().ifPresent(promo -> count(promo.code(), today, eligibleSubtotal));
    }

    private void count(String code, LocalDate today, Money eligibleSubtotal) {
        Optional<PromoCode> counted = promoCodes.update(code, promo -> used(promo, today, eligibleSubtotal));
        if (counted.isEmpty()) {
            throw CheckoutException.promoNotApplicable(PromoReason.UNKNOWN_CODE);
        }
    }

    private static PromoCode used(PromoCode promo, LocalDate today, Money eligibleSubtotal) {
        Optional<PromoReason> refusal = PromoReason.first(promo, today, eligibleSubtotal);
        if (refusal.isPresent()) {
            throw CheckoutException.promoNotApplicable(refusal.get());
        }
        return new PromoCode(promo.code(), promo.type(), promo.value(), promo.validFrom(), promo.validTo(),
                promo.usageLimit(), promo.usedCount() + 1, promo.minOrderAmount(), promo.active());
    }
}
