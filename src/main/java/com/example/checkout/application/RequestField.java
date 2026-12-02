package com.example.checkout.application;

import java.util.Optional;

/**
 * A field of a request as the client sent it: a value of the expected kind, no value at all (the field is absent or
 * {@code null}), or a value of another kind, such as text where a number is expected. A field that cannot be read is
 * refused with its name, so the client learns which field to fix.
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
     * The value of a field the request must have; an absent or malformed field is refused by its name.
     */
    public T required(String name) {
        return value.orElseThrow(() -> CheckoutException.invalid(name));
    }

    /**
     * The value of an optional field, the fallback when the field is absent; a malformed field is refused by its name.
     */
    public T orElse(String name, T fallback) {
        if (state == State.MALFORMED) {
            throw CheckoutException.invalid(name);
        }
        return value.orElse(fallback);
    }
}
