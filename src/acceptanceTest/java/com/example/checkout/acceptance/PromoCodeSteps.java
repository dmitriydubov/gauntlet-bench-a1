package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import tools.jackson.databind.JsonNode;

/**
 * Steps of the catalogue of promo codes: building a request to create one, sending it, reading a promo code.
 */
public class PromoCodeSteps {

    private static final String PROMO_CODES = "/api/promo-codes";
    private static final int CREATED = 201;

    private final Stand stand;

    public PromoCodeSteps(Stand stand) {
        this.stand = stand;
    }

    @Дано("тело запроса на создание промокода:")
    public void requestBody(String json) {
        stand.startBody(json);
    }

    @Дано("в теле запроса поле {word} равно {}")
    public void fieldIs(String field, String json) {
        stand.body().set(field, Stand.json(json));
    }

    @Дано("в теле запроса нет поля {word}")
    public void fieldIsAbsent(String field) {
        assertNotNull(stand.body().remove(field), field);
    }

    @Когда("в теле запроса поле {word} снова как в предыстории")
    public void fieldAsInBackground(String field) {
        JsonNode value = stand.background().get(field);
        assertNotNull(value, field);
        stand.body().set(field, value.deepCopy());
    }

    @Когда("отправляют запрос на создание промокода")
    public void create() {
        stand.postBody(PROMO_CODES);
    }

    @Дано("по телу запроса создан промокод")
    public void createdFromBody() {
        Stand.Reply reply = stand.postBody(PROMO_CODES);
        assertEquals(CREATED, reply.status(), reply.body());
    }

    @Дано("создан промокод:")
    public void created(String json) {
        Stand.Reply reply = stand.post(PROMO_CODES, json);
        assertEquals(CREATED, reply.status(), reply.body());
    }

    @Когда("запрашивают промокод {}")
    public void read(String code) {
        stand.get(PROMO_CODES + "/" + Stand.encoded(Stand.text(code)));
    }
}
