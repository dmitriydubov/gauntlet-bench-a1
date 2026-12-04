package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IdempotencyKeyTest {

    private static final String SMILE = "\uD83D\uDE00";

    @Test
    void noKeyIsNoKey() {
        assertEquals(Optional.empty(), IdempotencyKey.of(RequestField.absent()));
    }

    // Ключ берётся как прислан: пробелы по краям и регистр остаются.
    @ParameterizedTest
    @ValueSource(strings = {"order-7f3c", " order-7f3c ", "ORDER-7F3C", "\u00a0", "\u2007\u202f\u200b\ufeff"})
    void aKeyIsTakenAsSent(String key) {
        assertEquals(Optional.of(key), IdempotencyKey.of(RequestField.of(key)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t\n", "\u2003", "\u3000"})
    void anEmptyOrBlankKeyIsRefused(String key) {
        assertRefused(RequestField.of(key));
    }

    @Test
    void aKeyThatIsNotTextIsRefused() {
        assertRefused(RequestField.malformed());
    }

    // 64 символа Unicode — предел: U+1F600 в UTF-16 занимает две единицы, но считается одним символом.
    @Test
    void aKeyIsAtMost64UnicodeCharacters() {
        assertEquals(Optional.of("a".repeat(64)), IdempotencyKey.of(RequestField.of("a".repeat(64))));
        assertRefused(RequestField.of("a".repeat(65)));
        assertEquals(Optional.of(SMILE.repeat(64)), IdempotencyKey.of(RequestField.of(SMILE.repeat(64))));
        assertEquals(Optional.of(SMILE.repeat(33)), IdempotencyKey.of(RequestField.of(SMILE.repeat(33))));
        assertRefused(RequestField.of(SMILE.repeat(65)));
    }

    private static void assertRefused(RequestField<String> key) {
        CheckoutException e = assertThrows(CheckoutException.class, () -> IdempotencyKey.of(key));
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("VALIDATION", e.code());
        assertEquals("idempotencyKey", e.detail());
    }
}
