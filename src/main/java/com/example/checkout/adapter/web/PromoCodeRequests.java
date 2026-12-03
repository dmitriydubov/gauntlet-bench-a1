package com.example.checkout.adapter.web;

import com.example.checkout.application.PromoCodeDraft;
import com.example.checkout.application.RequestField;
import java.util.Map;
import java.util.Optional;

/**
 * Читает JSON-объект запросов с промокодом. Каждое поле сохраняет тип JSON, которого ждёт API: строка для кода, типа,
 * значения, дат и минимума, целое число в пределах {@code int} для лимита использований, {@code true} или
 * {@code false} для признака. Значение другого типа передаётся дальше как неверное, чтобы справочник назвал первое
 * неверное поле в порядке запроса.
 */
final class PromoCodeRequests {

    private PromoCodeRequests() {
    }

    static PromoCodeDraft draft(Map<String, Object> body) {
        return new PromoCodeDraft(field(body, "code", String.class), field(body, "type", String.class),
                field(body, "value", String.class), field(body, "validFrom", String.class),
                field(body, "validTo", String.class), field(body, "usageLimit", Integer.class),
                field(body, "minOrderAmount", String.class), field(body, "active", Boolean.class));
    }

    /**
     * Поле {@code code} запроса на применение промокода к корзине. Запрос без тела — то же, что тело без поля.
     */
    static RequestField<String> code(Optional<Map<String, Object>> body) {
        return body.map(fields -> field(fields, "code", String.class)).orElseGet(RequestField::absent);
    }

    private static <T> RequestField<T> field(Map<String, Object> body, String name, Class<T> kind) {
        Object value = body.get(name);
        if (value == null) {
            return RequestField.absent();
        }
        if (kind.isInstance(value)) {
            return RequestField.of(kind.cast(value));
        }
        return RequestField.malformed();
    }
}
