package com.example.checkout.adapter.web;

import com.example.checkout.application.PromoCodeDraft;
import com.example.checkout.application.RequestField;
import java.util.Map;

/**
 * Reads the JSON object of a request to create a promo code. Every field keeps the JSON kind the API expects: text
 * for the code, the type, the value, the dates and the minimum, a whole number within {@code int} for the usage
 * limit, {@code true} or {@code false} for the flag. A value of another kind is passed on as malformed, so that the
 * catalogue reports the first invalid field in the order of the request.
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
