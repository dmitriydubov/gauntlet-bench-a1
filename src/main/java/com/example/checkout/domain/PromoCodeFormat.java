package com.example.checkout.domain;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The text of a promo code. Spaces at the ends are dropped wherever a code comes in, and the case does not matter:
 * the service keeps and returns a code in upper case.
 */
public final class PromoCodeFormat {

    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9]{4,20}");

    private PromoCodeFormat() {
    }

    /**
     * The code as it was asked for: without spaces at the ends, in upper case, whatever characters it holds.
     */
    public static String normalize(String text) {
        return text.strip().toUpperCase(Locale.ROOT);
    }

    /**
     * The code as the service keeps it, when the text is 4 to 20 Latin letters and digits after the spaces at the
     * ends are dropped; empty otherwise.
     */
    public static Optional<String> wellFormed(String text) {
        return Optional.of(text.strip()).filter(CODE.asMatchPredicate()).map(PromoCodeFormat::normalize);
    }
}
