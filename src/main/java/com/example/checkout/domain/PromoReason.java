package com.example.checkout.domain;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

/**
 * Почему промокод не применим к корзине. Если причин несколько, называется первая в порядке этого перечисления.
 */
public enum PromoReason {

    /** Промокода с таким кодом нет; промокоду из справочника по этой причине не отказывают. */
    UNKNOWN_CODE((promo, today, eligible) -> false),
    INACTIVE((promo, today, eligible) -> !promo.active()),
    NOT_STARTED((promo, today, eligible) -> today.isBefore(promo.validFrom())),
    EXPIRED((promo, today, eligible) -> today.isAfter(promo.validTo())),
    USAGE_LIMIT_REACHED((promo, today, eligible) -> promo.usedCount() >= promo.usageLimit()),
    /** Сумма без акционных товаров равна нулю, в том числе в пустой корзине. */
    NO_ELIGIBLE_ITEMS((promo, today, eligible) -> !eligible.isPositive()),
    /** Сумма без акционных товаров меньше минимума промокода. */
    MIN_ORDER_NOT_MET((promo, today, eligible) -> eligible.compareTo(promo.minOrderAmount()) < 0);

    private final Rule rule;

    PromoReason(Rule rule) {
        this.rule = rule;
    }

    /**
     * Первая причина, по которой промокод из справочника сегодня не применим к корзине; пусто, если применим.
     *
     * @param today дата по Москве
     * @param eligibleSubtotal сумма корзины без акционных товаров
     */
    public static Optional<PromoReason> first(PromoCode promo, LocalDate today, Money eligibleSubtotal) {
        return Arrays.stream(values()).filter(reason -> reason.rule.refuses(promo, today, eligibleSubtotal))
                .findFirst();
    }

    /**
     * То же для промокода, которого может не быть в справочнике: его отсутствие — {@link #UNKNOWN_CODE}.
     */
    public static Optional<PromoReason> first(Optional<PromoCode> promo, LocalDate today, Money eligibleSubtotal) {
        return promo.map(found -> first(found, today, eligibleSubtotal)).orElse(Optional.of(UNKNOWN_CODE));
    }

    @FunctionalInterface
    private interface Rule {

        boolean refuses(PromoCode promo, LocalDate today, Money eligibleSubtotal);
    }
}
