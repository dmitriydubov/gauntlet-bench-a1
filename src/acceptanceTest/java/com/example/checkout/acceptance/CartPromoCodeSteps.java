package com.example.checkout.acceptance;

import io.cucumber.java.ru.Когда;

/**
 * Шаги применения и снятия промокода корзины. Значение кода подставляется в тело {@code {"code": …}} текстом, как
 * записано в сценарии: строка в кавычках, число, null или объект. Битая запись даёт битое тело запроса, и отказ
 * виден в ответе сервиса.
 */
public class CartPromoCodeSteps {

    private final Stand stand;

    public CartPromoCodeSteps(Stand stand) {
        this.stand = stand;
    }

    @Когда("к корзине применяют промокод {}")
    public void apply(String code) {
        applyTo(stand.cartId(), code);
    }

    @Когда("к корзине {string} применяют промокод {}")
    public void applyToNamed(String name, String code) {
        applyTo(stand.cartIdOf(name), code);
    }

    @Когда("применение промокода запрашивают без поля code")
    public void applyWithoutCode() {
        stand.post(promoCodePath(stand.cartId()), "{}");
    }

    @Когда("применение промокода запрашивают без тела")
    public void applyWithoutBody() {
        stand.postWithoutBody(promoCodePath(stand.cartId()));
    }

    @Когда("применение промокода запрашивают с телом {}")
    public void applyWithBody(String body) {
        stand.post(promoCodePath(stand.cartId()), body);
    }

    @Когда("с корзины снимают промокод")
    public void remove() {
        removeFrom(stand.cartId());
    }

    @Когда("с корзины {string} снимают промокод")
    public void removeFromNamed(String name) {
        removeFrom(stand.cartIdOf(name));
    }

    private void applyTo(String cartId, String code) {
        stand.post(promoCodePath(cartId), "{\"code\": " + code + "}");
    }

    private void removeFrom(String cartId) {
        stand.delete(promoCodePath(cartId));
    }

    private static String promoCodePath(String cartId) {
        return "/api/carts/" + Stand.encoded(cartId) + "/promo-code";
    }
}
