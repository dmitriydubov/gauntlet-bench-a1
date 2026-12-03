package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.cucumber.java.ru.Тогда;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Шаги, которые проверяют корзину в последнем ответе сервиса: закреплённый промокод, суммы и порядок ключей.
 * Шаги «в корзине …» ждут ответа 200.
 */
public class CartReplySteps {

    private static final int OK = 200;
    private static final String KEY_SEPARATOR = ", ";

    private final Stand stand;

    public CartReplySteps(Stand stand) {
        this.stand = stand;
    }

    @Тогда("в корзине промокод {string} применим")
    public void promoApplies(String code) {
        JsonNode promo = pinnedPromo(code);
        assertEquals(Stand.json("true"), promo.get("applicable"), promo.toString());
        assertTrue(promo.get("reason").isNull(), promo.toString());
    }

    @Тогда("в корзине промокод {string} не применим по причине {string}")
    public void promoDoesNotApply(String code, String reason) {
        JsonNode promo = pinnedPromo(code);
        assertEquals(Stand.json("false"), promo.get("applicable"), promo.toString());
        assertEquals(reason, promo.get("reason").stringValue(), promo.toString());
    }

    @Тогда("в корзине нет промокода")
    public void noPromo() {
        JsonNode cart = cart();
        assertTrue(cart.has("promo"), cart.toString());
        assertTrue(cart.get("promo").isNull(), cart.toString());
    }

    @Тогда("в корзине скидка {string} и к оплате {string}")
    public void discountAndTotal(String discount, String total) {
        JsonNode cart = cart();
        assertEquals(discount, cart.get("discount").stringValue(), cart.toString());
        assertEquals(total, cart.get("total").stringValue(), cart.toString());
    }

    @Тогда("в корзине сумма {string}, без акционных {string}, скидка {string} и к оплате {string}")
    public void sums(String subtotal, String eligibleSubtotal, String discount, String total) {
        JsonNode cart = cart();
        assertEquals(subtotal, cart.get("subtotal").stringValue(), cart.toString());
        assertEquals(eligibleSubtotal, cart.get("eligibleSubtotal").stringValue(), cart.toString());
        discountAndTotal(discount, total);
    }

    @Тогда("ключи корзины в ответе идут в порядке {}")
    public void cartKeys(String keys) {
        JsonNode cart = stand.reply().json();
        assertEquals(List.of(keys.split(KEY_SEPARATOR)), List.copyOf(cart.propertyNames()), cart.toString());
    }

    @Тогда("ключи промокода в корзине идут в порядке {}")
    public void promoKeys(String keys) {
        JsonNode promo = stand.reply().json().get("promo");
        assertEquals(List.of(keys.split(KEY_SEPARATOR)), List.copyOf(promo.propertyNames()), promo.toString());
    }

    private JsonNode pinnedPromo(String code) {
        JsonNode promo = cart().get("promo");
        assertEquals(code, promo.get("code").stringValue(), promo.toString());
        return promo;
    }

    private JsonNode cart() {
        Stand.Reply reply = stand.reply();
        assertEquals(OK, reply.status(), reply.body());
        return reply.json();
    }
}
