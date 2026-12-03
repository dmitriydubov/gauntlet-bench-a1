package com.example.checkout.application;

import java.util.Optional;

/**
 * Ключ повтора запроса на оформление заказа: необязательная строка, непустая и не длиннее 64 символов Unicode. Длина
 * считается в кодовых точках, а не в единицах UTF-16. Ключ берётся как прислан, без обрезки пробелов и смены
 * регистра; строка из одних пробельных символов в смысле {@link Character#isWhitespace(int)} считается пустой.
 */
public final class IdempotencyKey {

    private static final String FIELD = "idempotencyKey";
    private static final int MAX_CODE_POINTS = 64;

    private IdempotencyKey() {
    }

    /**
     * Ключ запроса; пусто, если ключа нет. Неверный ключ — 400 с полем {@code idempotencyKey}.
     */
    public static Optional<String> of(RequestField<String> field) {
        return field.optional(FIELD).map(IdempotencyKey::checked);
    }

    private static String checked(String key) {
        if (key.isBlank() || key.codePointCount(0, key.length()) > MAX_CODE_POINTS) {
            throw CheckoutException.invalid(FIELD);
        }
        return key;
    }
}
