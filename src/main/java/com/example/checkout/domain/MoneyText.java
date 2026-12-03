package com.example.checkout.domain;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Amounts that come in as text, where a text that is not an amount is an ordinary answer rather than an error. Only
 * the plain decimal notation is read ({@code "1000"}, {@code "99.90"}, {@code "-0.01"}), at most as long as the JSON
 * parser lets a number be: an exponent such as {@code "1E+2147483647"} or a megabyte of digits would make the reading
 * itself fail or take seconds.
 */
public final class MoneyText {

    private static final int MAX_LENGTH = 1000;
    private static final Pattern PLAIN = Pattern.compile("[+-]?[0-9]+(\\.[0-9]+)?");

    private MoneyText() {
    }

    /**
     * The amount by the rules of {@link Money#parse}; empty when the text is not a plain amount.
     */
    public static Optional<Money> read(String text) {
        return Optional.of(text.trim()).filter(plain -> plain.length() <= MAX_LENGTH)
                .filter(PLAIN.asMatchPredicate()).flatMap(MoneyText::parse);
    }

    private static Optional<Money> parse(String plain) {
        try {
            return Optional.of(Money.parse(plain));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
