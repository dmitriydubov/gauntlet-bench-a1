package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.cucumber.java.ru.Когда;
import io.cucumber.java.ru.Тогда;
import java.time.LocalDateTime;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * Шаги оформления и чтения заказа. Значение ключа повтора в шаге «… с ключом …» уходит в поле idempotencyKey как
 * запись JSON: строка в кавычках с экранированием JSON, число, true, null, объект или массив.
 */
public class OrderSteps {

    private static final String ORDERS = "/api/orders";
    private static final int CREATED = 201;

    private final Stand stand;
    private final StandClock clock;

    public OrderSteps(Stand stand, StandClock clock) {
        this.stand = stand;
        this.clock = clock;
    }

    @Когда("оформляют заказ")
    public void place() {
        placeFor(stand.cartId(), Optional.empty());
    }

    @Когда("оформляют заказ корзины {string}")
    public void placeNamed(String name) {
        placeFor(stand.cartIdOf(name), Optional.empty());
    }

    @Когда("оформляют заказ с ключом {}")
    public void placeWithKey(String key) {
        placeFor(stand.cartId(), Optional.of(Stand.json(key)));
    }

    @Когда("оформляют заказ корзины {string} с ключом {}")
    public void placeNamedWithKey(String name, String key) {
        placeFor(stand.cartIdOf(name), Optional.of(Stand.json(key)));
    }

    @Когда("оформление заказа запрашивают без тела")
    public void placeWithoutBody() {
        stand.postWithoutBody(ORDERS);
    }

    @Когда("оформление заказа запрашивают с телом {}")
    public void placeWithBody(String body) {
        stand.post(ORDERS, body);
    }

    @Когда("в {} по Москве оформляют заказ")
    public void placeAt(String time) {
        clock.setInMoscow(LocalDateTime.parse(time));
        place();
    }

    @Когда("за минуту до {} по Москве оформляют заказ")
    public void placeAMinuteBefore(String time) {
        clock.setInMoscow(LocalDateTime.parse(time).minusMinutes(1));
        place();
    }

    @Когда("запрашивают заказ {string}")
    public void read(String name) {
        stand.get(ORDERS + "/" + Stand.encoded(stand.rememberedOrder(name).get("id").stringValue()));
    }

    /**
     * Ключ из N повторов символа оформляет заказ корзины сценария, ключ из N + 1 повторов получает отказ.
     */
    @Тогда("ключ из {int} символов {} принят, а на символ длиннее сервис отвечает {int} с ошибкой {string} и подробностью {string}")
    public void keyLength(int length, String symbol, int status, String error, String detail) {
        String character = Stand.text(symbol);
        Stand.Reply accepted = placeFor(stand.cartId(), Optional.of(Stand.string(character.repeat(length))));
        assertEquals(CREATED, accepted.status(), accepted.body());
        assertTrue(accepted.json().get("id").isString(), accepted.body());
        Stand.Reply refused = placeFor(stand.cartId(), Optional.of(Stand.string(character.repeat(length + 1))));
        assertEquals(status, refused.status(), refused.body());
        JsonNode body = refused.json();
        assertEquals(error, body.get("error").stringValue(), body.toString());
        assertEquals(detail, body.get("detail").stringValue(), body.toString());
    }

    private Stand.Reply placeFor(String cartId, Optional<JsonNode> key) {
        return stand.post(ORDERS, Stand.orderBody(cartId, key));
    }
}
