package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import java.time.LocalDateTime;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Steps of a cart and a promo code check against it: the time in Moscow, the catalogue, the cart and the check.
 */
public class PromoCheckSteps {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int CREATED = 201;
    private static final int OK = 200;

    private final Stand stand;
    private final StandClock clock;

    public PromoCheckSteps(Stand stand, StandClock clock) {
        this.stand = stand;
        this.clock = clock;
    }

    @Дано("сейчас {} по Москве")
    public void now(String time) {
        clock.setInMoscow(LocalDateTime.parse(time));
    }

    @Дано("в каталоге товары:")
    public void products(DataTable table) {
        for (Map<String, String> row : table.asMaps()) {
            ObjectNode product = JSON.createObjectNode().put("sku", row.get("sku")).put("name", row.get("name"))
                    .put("price", row.get("price")).put("promotional", Boolean.parseBoolean(row.get("promotional")));
            Stand.Reply reply = stand.post("/api/products", JSON.writeValueAsString(product));
            assertEquals(CREATED, reply.status(), reply.body());
        }
    }

    @Дано("пустая корзина")
    public void emptyCart() {
        Stand.Reply reply = stand.post("/api/carts", "");
        assertEquals(CREATED, reply.status(), reply.body());
        stand.cartId(reply.json().get("id").stringValue());
    }

    @Когда("в корзину добавляют товар {word} в количестве {int}")
    public void addItem(String sku, int quantity) {
        ObjectNode item = JSON.createObjectNode().put("sku", sku).put("quantity", quantity);
        Stand.Reply reply = stand.post("/api/carts/" + stand.cartId() + "/items", JSON.writeValueAsString(item));
        assertEquals(OK, reply.status(), reply.body());
    }

    @Когда("проверяют промокод {}")
    public void check(String code) {
        checkIn(stand.cartId(), code);
    }

    @Когда("за минуту до {} по Москве проверяют промокод {}")
    public void checkAMinuteBefore(String time, String code) {
        clock.setInMoscow(LocalDateTime.parse(time).minusMinutes(1));
        check(code);
    }

    @Когда("в {} по Москве проверяют промокод {}")
    public void checkAt(String time, String code) {
        clock.setInMoscow(LocalDateTime.parse(time));
        check(code);
    }

    @Когда("в корзине {string} проверяют промокод {}")
    public void checkIn(String cartId, String code) {
        stand.get(checkPath(cartId) + "?code=" + Stand.encoded(Stand.text(code)));
    }

    @Когда("проверку промокода запрашивают без параметра code")
    public void checkWithoutCode() {
        checkWithoutCodeIn(stand.cartId());
    }

    @Когда("в корзине {string} проверку промокода запрашивают без параметра code")
    public void checkWithoutCodeIn(String cartId) {
        stand.get(checkPath(cartId));
    }

    private static String checkPath(String cartId) {
        return "/api/carts/" + Stand.encoded(cartId) + "/promo-check";
    }
}
