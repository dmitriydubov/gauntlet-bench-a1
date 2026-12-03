package com.example.checkout.domain;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Amounts as the API takes them in text: digits with at most two decimal places after a point ({@code "1000"},
 * {@code "99.9"}, {@code "0.01"}), without a sign, spaces or an exponent, at most as long as the JSON parser lets a
 * number be. Any other text is no amount; a text that is not checked this way could make the reading itself fail
 * ({@code "1E+2147483647"}) or take seconds (a megabyte of digits).
 */
public final class MoneyText {

    private static final int MAX_LENGTH = 1000;
    private static final Pattern PLAIN = Pattern.compile("[0-9]+(\\.[0-9]{1,2})?");

    private MoneyText() {
    }

    /**
     * The amount written in the text, or empty when the text is not an amount in this form.
     */
    public static Optional<Money> read(String text) {
        return Optional.of(text).filter(plain -> plain.length() <= MAX_LENGTH).filter(PLAIN.asMatchPredicate())
                .map(Money::parse);
    }
}
