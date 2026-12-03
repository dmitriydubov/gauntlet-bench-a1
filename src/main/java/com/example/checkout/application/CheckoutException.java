package com.example.checkout.application;

import com.example.checkout.domain.PromoReason;

/**
 * Отказ сервиса в запросе. Вид отказа задаёт HTTP-статус, код и подробность уходят клиенту как
 * {@code {"error": код, "detail": подробность}}.
 */
public final class CheckoutException extends RuntimeException {

    /**
     * Почему запрос отклонён.
     */
    public enum Kind {
        /** Запрос составлен неверно: HTTP 400. */
        INVALID,
        /** То, что назвал запрос, не существует: HTTP 404. */
        NOT_FOUND,
        /** Запрос противоречит текущему состоянию: HTTP 409. */
        CONFLICT,
        /** Запрос составлен верно, но его отклоняет бизнес-правило: HTTP 422. */
        UNPROCESSABLE
    }

    private static final String PROMO_NOT_APPLICABLE = "PROMO_NOT_APPLICABLE";

    private final Kind kind;
    private final String code;
    private final String detail;

    private CheckoutException(Kind kind, String code, String detail) {
        super(code + ": " + detail);
        this.kind = kind;
        this.code = code;
        this.detail = detail;
    }

    public static CheckoutException invalid(String field) {
        return new CheckoutException(Kind.INVALID, "VALIDATION", field);
    }

    public static CheckoutException notFound(String what, String id) {
        return new CheckoutException(Kind.NOT_FOUND, "NOT_FOUND", what + " " + id);
    }

    public static CheckoutException conflict(String code, String detail) {
        return new CheckoutException(Kind.CONFLICT, code, detail);
    }

    public static CheckoutException unprocessable(String code, String detail) {
        return new CheckoutException(Kind.UNPROCESSABLE, code, detail);
    }

    /**
     * Промокод не применим: 422 {@code PROMO_NOT_APPLICABLE}, подробность — причина. Так отказывают и применение
     * промокода к корзине, и заказ.
     */
    public static CheckoutException promoNotApplicable(PromoReason reason) {
        return unprocessable(PROMO_NOT_APPLICABLE, reason.name());
    }

    public Kind kind() {
        return kind;
    }

    public String code() {
        return code;
    }

    public String detail() {
        return detail;
    }
}
