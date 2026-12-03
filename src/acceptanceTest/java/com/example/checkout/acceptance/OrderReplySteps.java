package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.cucumber.java.ru.Тогда;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * Шаги, которые проверяют заказ в последнем ответе сервиса: суммы и промокод, совпадение с запомненным заказом,
 * порядок ключей, отказ о корзине сценария.
 */
public class OrderReplySteps {

    private static final Set<Integer> ORDER_STATUSES = Set.of(200, 201);
    private static final String KEY_SEPARATOR = ", ";

    private final Stand stand;

    public OrderReplySteps(Stand stand) {
        this.stand = stand;
    }

    @Тогда("сервис отвечает {int} заказом на сумму {string} с промокодом {string}, скидкой {string} и к оплате {string}")
    public void orderWithPromoCode(int status, String subtotal, String code, String discount, String total) {
        JsonNode order = replied(status);
        assertEquals(code, order.get("promoCode").stringValue(), order.toString());
        assertSums(order, subtotal, discount, total);
    }

    @Тогда("сервис отвечает {int} заказом на сумму {string} без промокода, скидкой {string} и к оплате {string}")
    public void orderWithoutPromoCode(int status, String subtotal, String discount, String total) {
        JsonNode order = replied(status);
        assertTrue(order.has("promoCode"), order.toString());
        assertTrue(order.get("promoCode").isNull(), order.toString());
        assertSums(order, subtotal, discount, total);
    }

    @Тогда("запоминают заказ {string}")
    public void remember(String name) {
        Stand.Reply reply = stand.reply();
        assertTrue(ORDER_STATUSES.contains(reply.status()), reply.body());
        JsonNode order = reply.json();
        assertTrue(order.get("id").isString(), reply.body());
        stand.rememberOrder(name, order);
    }

    @Тогда("сервис отвечает {int} заказом {string}")
    public void sameOrder(int status, String name) {
        assertEquals(stand.rememberedOrder(name), replied(status));
    }

    @Тогда("сервис отвечает {int} новым заказом, а не {string}")
    public void newOrder(int status, String name) {
        JsonNode order = replied(status);
        assertTrue(order.get("id").isString(), order.toString());
        assertNotEquals(stand.rememberedOrder(name).get("id"), order.get("id"), order.toString());
    }

    @Тогда("сервис отвечает {int} с ошибкой {string} о корзине {string}")
    public void refusedAboutCart(int status, String error, String name) {
        JsonNode body = replied(status);
        assertEquals(error, body.get("error").stringValue(), body.toString());
        assertEquals(stand.cartIdOf(name), body.get("detail").stringValue(), body.toString());
    }

    @Тогда("ключи заказа в ответе идут в порядке {}")
    public void orderKeys(String keys) {
        JsonNode order = stand.reply().json();
        assertEquals(List.of(keys.split(KEY_SEPARATOR)), List.copyOf(order.propertyNames()), order.toString());
    }

    private static void assertSums(JsonNode order, String subtotal, String discount, String total) {
        assertEquals(subtotal, order.get("subtotal").stringValue(), order.toString());
        assertEquals(discount, order.get("discount").stringValue(), order.toString());
        assertEquals(total, order.get("total").stringValue(), order.toString());
    }

    private JsonNode replied(int status) {
        Stand.Reply reply = stand.reply();
        assertEquals(status, reply.status(), reply.body());
        return reply.json();
    }
}
