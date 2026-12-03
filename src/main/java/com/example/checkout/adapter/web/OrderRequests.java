package com.example.checkout.adapter.web;

import com.example.checkout.application.RequestField;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * Читает ключ повтора из тела запроса на оформление заказа так, как его прислал клиент: строка JSON — ключ,
 * отсутствие поля и {@code null} — ключа нет, значение другого типа JSON — неверное поле.
 */
final class OrderRequests {

    private OrderRequests() {
    }

    /**
     * @param value поле {@code idempotencyKey} тела: Jackson даёт {@code null}, если поля нет, и узел {@code null},
     *     если поле прислано со значением {@code null}
     */
    static RequestField<String> idempotencyKey(JsonNode value) {
        return Optional.ofNullable(value).filter(node -> !node.isNull()).map(OrderRequests::text)
                .orElseGet(RequestField::absent);
    }

    private static RequestField<String> text(JsonNode node) {
        return node.isString() ? RequestField.of(node.stringValue()) : RequestField.malformed();
    }
}
