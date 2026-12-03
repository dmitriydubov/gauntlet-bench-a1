package com.example.checkout.application;

import java.util.Optional;

/**
 * Поле запроса так, как его прислал клиент: значение ожидаемого типа, отсутствие значения (поля нет или оно
 * {@code null}) или значение другого типа, например текст вместо числа. Поле, которое нельзя прочитать, отклоняется
 * по имени, чтобы клиент знал, что исправить.
 */
public final class RequestField<T> {

    private enum State { GIVEN, ABSENT, MALFORMED }

    private final State state;
    private final Optional<T> value;

    private RequestField(State state, Optional<T> value) {
        this.state = state;
        this.value = value;
    }

    public static <T> RequestField<T> of(T value) {
        return new RequestField<>(State.GIVEN, Optional.of(value));
    }

    public static <T> RequestField<T> absent() {
        return new RequestField<>(State.ABSENT, Optional.empty());
    }

    public static <T> RequestField<T> malformed() {
        return new RequestField<>(State.MALFORMED, Optional.empty());
    }

    /**
     * Значение обязательного поля; отсутствующее поле и поле другого типа отклоняются по имени.
     */
    public T required(String name) {
        return value.orElseThrow(() -> CheckoutException.invalid(name));
    }

    /**
     * Значение необязательного поля или значение по умолчанию, если поля нет; поле другого типа отклоняется по имени.
     */
    public T orElse(String name, T fallback) {
        return optional(name).orElse(fallback);
    }

    /**
     * Значение необязательного поля; пусто, если поля нет. Поле другого типа отклоняется по имени.
     */
    public Optional<T> optional(String name) {
        if (state == State.MALFORMED) {
            throw CheckoutException.invalid(name);
        }
        return value;
    }
}
