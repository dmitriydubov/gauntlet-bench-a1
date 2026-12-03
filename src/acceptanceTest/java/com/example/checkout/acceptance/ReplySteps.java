package com.example.checkout.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.cucumber.java.ru.Тогда;
import tools.jackson.databind.JsonNode;

/**
 * Steps that check the last reply of the service: its status, its whole body or one field, a refusal, the outcome of
 * a promo code check.
 */
public class ReplySteps {

    private static final int OK = 200;

    private final Stand stand;

    public ReplySteps(Stand stand) {
        this.stand = stand;
    }

    @Тогда("сервис отвечает {int} и телом:")
    public void repliesWithBody(int status, String json) {
        Stand.Reply reply = replied(status);
        assertEquals(Stand.json(json), reply.json(), reply.body());
    }

    @Тогда("сервис отвечает {int}, и в промокоде поле {word} равно {}")
    public void repliesWithField(int status, String field, String json) {
        Stand.Reply reply = replied(status);
        assertEquals(Stand.json(json), reply.json().get(field), reply.body());
    }

    @Тогда("сервис отвечает {int} с ошибкой {string} и подробностью {string}")
    public void refuses(int status, String error, String detail) {
        JsonNode body = replied(status).json();
        assertEquals(error, body.get("error").stringValue(), body.toString());
        assertEquals(detail, body.get("detail").stringValue(), body.toString());
    }

    @Тогда("промокод не применим по причине {string}")
    public void notApplicable(String reason) {
        JsonNode body = replied(OK).json();
        assertEquals(Stand.json("false"), body.get("applicable"), body.toString());
        assertEquals(reason, body.get("reason").stringValue(), body.toString());
    }

    @Тогда("промокод применим")
    public void applicable() {
        JsonNode body = replied(OK).json();
        assertEquals(Stand.json("true"), body.get("applicable"), body.toString());
        assertTrue(body.get("reason").isNull(), body.toString());
    }

    private Stand.Reply replied(int status) {
        Stand.Reply reply = stand.reply();
        assertEquals(status, reply.status(), reply.body());
        return reply;
    }
}
