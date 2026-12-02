package com.example.checkout.domain;

import java.util.Optional;

/**
 * Amounts that come in as text, where a text that is not an amount is an ordinary answer rather than an error.
 */
public final class MoneyText {

    private MoneyText() {
    }

    /**
     * The amount by the rules of {@link Money#parse}; empty when the text is not an amount.
     */
    public static Optional<Money> read(String text) {
        try {
            return Optional.of(Money.parse(text));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
