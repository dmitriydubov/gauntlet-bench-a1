package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import io.cucumber.java.ru.Тогда;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * Шаги одновременных заказов: запросы уходят все сразу, шаги проверки считают собранные ответы по статусам. Каким
 * запросам достались заказ и отказы, шаги не проверяют: это не задано.
 */
public class ConcurrentOrderSteps {

    private static final String ORDERS = "/api/orders";
    private static final int CREATED = 201;
    private static final int OK = 200;

    private final Stand stand;
    private final List<String> carts = new ArrayList<>();
    private List<Stand.Reply> replies = List.of();

    public ConcurrentOrderSteps(Stand stand) {
        this.stand = stand;
    }

    @Дано("{int} корзин с товаром {word} и промокодом {}")
    public void cartsWithPromoCode(int count, String sku, String code) {
        for (int i = 0; i < count; i++) {
            String cartId = stand.createCart();
            stand.addItem(cartId, sku, 1);
            Stand.Reply applied = stand.post("/api/carts/" + Stand.encoded(cartId) + "/promo-code",
                    "{\"code\": " + code + "}");
            assertEquals(OK, applied.status(), applied.body());
            carts.add(cartId);
        }
    }

    @Когда("одновременно оформляют заказы всех корзин")
    public void placeAllCarts() {
        replies = stand.postAtOnce(ORDERS, carts.stream().map(id -> Stand.orderBody(id, Optional.empty())).toList());
    }

    @Когда("одновременно оформляют заказы всех корзин с ключом {}")
    public void placeAllCartsWithKey(String key) {
        JsonNode value = Stand.json(key);
        replies = stand.postAtOnce(ORDERS, carts.stream().map(id -> Stand.orderBody(id, Optional.of(value))).toList());
    }

    @Когда("одновременно {int} раз оформляют заказ с ключом {}")
    public void placeTimesWithKey(int times, String key) {
        String body = Stand.orderBody(stand.cartId(), Optional.of(Stand.json(key)));
        replies = stand.postAtOnce(ORDERS, Collections.nCopies(times, body));
    }

    @Тогда("ответов 201 — {int}, ответов 200 — {int}, и у всех один заказ")
    public void oneOrder(int created, int repeated) {
        assertEquals(created, count(CREATED), replies.toString());
        assertEquals(repeated, count(OK), replies.toString());
        assertEquals(created + repeated, replies.size(), replies.toString());
        assertEquals(1, replies.stream().map(reply -> reply.json().get("id")).collect(Collectors.toSet()).size(),
                replies.toString());
    }

    @Тогда("ответов 201 — {int}, ответов {int} — {int} с ошибкой {string} и подробностью {string}")
    public void createdAndRefused(int created, int status, int refused, String error, String detail) {
        assertEquals(created, count(CREATED), replies.toString());
        assertEquals(refused, count(status), replies.toString());
        assertEquals(created + refused, replies.size(), replies.toString());
        for (Stand.Reply reply : replies.stream().filter(reply -> reply.status() == status).toList()) {
            JsonNode body = reply.json();
            assertEquals(error, body.get("error").stringValue(), body.toString());
            assertEquals(detail, body.get("detail").stringValue(), body.toString());
        }
    }

    private long count(int status) {
        return replies.stream().filter(reply -> reply.status() == status).count();
    }
}
