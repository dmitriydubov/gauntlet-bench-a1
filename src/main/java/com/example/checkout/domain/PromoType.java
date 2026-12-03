package com.example.checkout.domain;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How a promo code discounts. The type decides which values a code may carry and how the value is written.
 */
public enum PromoType {

    /**
     * A percentage of the amount without promotional products: a whole number from 1 to 100, written as {@code "10"}.
     */
    PERCENT {
        @Override
        public Optional<BigDecimal> value(String text) {
            Matcher digits = DIGITS.matcher(text);
            return Optional.of(digits).filter(Matcher::matches).map(match -> new BigDecimal(match.group(1)))
                    .filter(percent -> percent.signum() > 0 && percent.compareTo(WHOLE) <= 0);
        }
    },

    /**
     * A fixed amount of roubles: more than zero with at most two decimal places, written as {@code "500.00"}.
     */
    FIXED {
        @Override
        public Optional<BigDecimal> value(String text) {
            return MoneyText.read(text).filter(Money::isPositive).map(Money::amount);
        }
    };

    /** Leading zeros, then at most three digits: a longer number is never from 1 to 100 and is not read at all. */
    private static final Pattern DIGITS = Pattern.compile("0*([0-9]{1,3})");
    private static final BigDecimal WHOLE = BigDecimal.valueOf(100);

    /**
     * The value of a promo code of this type, or empty when the text is not a value of this type.
     */
    public abstract Optional<BigDecimal> value(String text);
}
