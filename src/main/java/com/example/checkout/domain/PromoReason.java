package com.example.checkout.domain;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;

/**
 * Why a promo code does not apply to a cart. When several reasons hold, the first one in this order is reported.
 */
public enum PromoReason {

    /** There is no such code; an existing code is never refused for this reason. */
    UNKNOWN_CODE((promo, today, eligible) -> false),
    INACTIVE((promo, today, eligible) -> !promo.active()),
    NOT_STARTED((promo, today, eligible) -> today.isBefore(promo.validFrom())),
    EXPIRED((promo, today, eligible) -> today.isAfter(promo.validTo())),
    USAGE_LIMIT_REACHED((promo, today, eligible) -> promo.usedCount() >= promo.usageLimit()),
    /** The amount without promotional products is zero, an empty cart included. */
    NO_ELIGIBLE_ITEMS((promo, today, eligible) -> !eligible.isPositive()),
    /** The amount without promotional products is less than the minimum of the code. */
    MIN_ORDER_NOT_MET((promo, today, eligible) -> eligible.compareTo(promo.minOrderAmount()) < 0);

    private final Rule rule;

    PromoReason(Rule rule) {
        this.rule = rule;
    }

    /**
     * The first reason that keeps an existing promo code from a cart today, or empty when the code applies.
     *
     * @param today the date in Moscow
     * @param eligibleSubtotal the amount of the cart without promotional products
     */
    public static Optional<PromoReason> first(PromoCode promo, LocalDate today, Money eligibleSubtotal) {
        return Arrays.stream(values()).filter(reason -> reason.rule.refuses(promo, today, eligibleSubtotal))
                .findFirst();
    }

    @FunctionalInterface
    private interface Rule {

        boolean refuses(PromoCode promo, LocalDate today, Money eligibleSubtotal);
    }
}
