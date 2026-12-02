package com.example.checkout.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A promo code of the catalogue. The code is in upper case; the value is a whole percentage for
 * {@link PromoType#PERCENT} and an amount with kopecks for {@link PromoType#FIXED}; both dates are calendar dates in
 * Moscow and both are included.
 */
public record PromoCode(String code, PromoType type, BigDecimal value, LocalDate validFrom, LocalDate validTo,
        int usageLimit, int usedCount, Money minOrderAmount, boolean active) {
}
