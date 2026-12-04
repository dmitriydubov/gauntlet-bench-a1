package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.web.ApiViews.PlaceOrderRequest;
import com.example.checkout.application.CheckoutException;
import com.example.checkout.application.RequestField;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class OrderRequestsTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void aKeyThatIsAJsonStringIsTakenAsSent() {
        assertEquals(Optional.of(" order-7f3c "), key("{\"cartId\": \"a\", \"idempotencyKey\": \" order-7f3c \"}")
                .optional("idempotencyKey"));
        assertEquals(Optional.of("123"), key("{\"cartId\": \"a\", \"idempotencyKey\": \"123\"}")
                .optional("idempotencyKey"));
    }

    // Поля нет или оно null — ключа нет.
    @ParameterizedTest
    @ValueSource(strings = {"{\"cartId\": \"a\"}", "{\"cartId\": \"a\", \"idempotencyKey\": null}"})
    void anAbsentOrNullKeyIsNoKey(String body) {
        assertEquals(Optional.empty(), key(body).optional("idempotencyKey"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "1.5", "true", "{\"key\": \"order-7f3c\"}", "[\"order-7f3c\"]"})
    void aKeyThatIsNotAJsonStringIsMalformed(String value) {
        RequestField<String> key = key("{\"cartId\": \"a\", \"idempotencyKey\": " + value + "}");
        CheckoutException e = assertThrows(CheckoutException.class, () -> key.optional("idempotencyKey"));
        assertEquals("idempotencyKey", e.detail());
    }

    // cartId читается, как раньше: число приводится к строке.
    @Test
    void theCartIdIsReadAsBefore() {
        assertEquals("123", JSON.readValue("{\"cartId\": 123}", PlaceOrderRequest.class).cartId());
    }

    private static RequestField<String> key(String body) {
        return OrderRequests.idempotencyKey(JSON.readValue(body, PlaceOrderRequest.class).idempotencyKey());
    }
}
