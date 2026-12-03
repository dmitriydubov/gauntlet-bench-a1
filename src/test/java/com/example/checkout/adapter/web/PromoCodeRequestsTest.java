package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.application.CheckoutException;
import com.example.checkout.application.PromoCodeDraft;
import com.example.checkout.application.RequestField;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class PromoCodeRequestsTest {

    @Test
    void theCodeToApplyIsTakenAsText() {
        assertEquals(" summer10 ", PromoCodeRequests.code(Optional.of(Map.of("code", " summer10 "))).required("code"));
    }

    // Нет тела, нет поля, null, число или объект вместо строки — отказ с полем code.
    @Test
    void aCodeToApplyThatIsAbsentOrNotTextIsRefused() {
        Map<String, Object> nullCode = new HashMap<>();
        nullCode.put("code", null);
        assertRefused("code", PromoCodeRequests.code(Optional.empty()));
        assertRefused("code", PromoCodeRequests.code(Optional.of(Map.of())));
        assertRefused("code", PromoCodeRequests.code(Optional.of(nullCode)));
        assertRefused("code", PromoCodeRequests.code(Optional.of(Map.of("code", 1234))));
        assertRefused("code", PromoCodeRequests.code(Optional.of(Map.of("code", Map.of("code", "summer10")))));
    }

    @Test
    void fieldsOfTheExpectedKindAreTaken() {
        PromoCodeDraft draft = PromoCodeRequests.draft(Map.of("code", "summer10", "type", "PERCENT", "value", "10",
                "validFrom", "2027-06-01", "validTo", "2027-08-31", "usageLimit", 100, "minOrderAmount", "1000",
                "active", false));
        assertEquals("summer10", draft.code().required("code"));
        assertEquals("PERCENT", draft.type().required("type"));
        assertEquals("10", draft.value().required("value"));
        assertEquals("2027-06-01", draft.validFrom().required("validFrom"));
        assertEquals("2027-08-31", draft.validTo().required("validTo"));
        assertEquals(100, draft.usageLimit().required("usageLimit"));
        assertEquals("1000", draft.minOrderAmount().required("minOrderAmount"));
        assertEquals(false, draft.active().required("active"));
    }

    @Test
    void absentAndNullFieldsAreAbsent() {
        Map<String, Object> body = new HashMap<>();
        body.put("minOrderAmount", null);
        PromoCodeDraft draft = PromoCodeRequests.draft(body);
        assertEquals("0", draft.minOrderAmount().orElse("minOrderAmount", "0"));
        assertEquals(true, draft.active().orElse("active", Boolean.TRUE));
        assertRefused("code", draft.code());
        assertRefused("usageLimit", draft.usageLimit());
    }

    @Test
    void fieldsOfAnotherKindAreMalformed() {
        PromoCodeDraft draft = PromoCodeRequests.draft(Map.of("code", 2027, "type", true, "value", 10,
                "validFrom", 20270601, "validTo", Map.of(), "usageLimit", "100", "minOrderAmount", 1000,
                "active", "true"));
        assertMalformed("code", draft, PromoCodeDraft::code);
        assertMalformed("type", draft, PromoCodeDraft::type);
        assertMalformed("value", draft, PromoCodeDraft::value);
        assertMalformed("validFrom", draft, PromoCodeDraft::validFrom);
        assertMalformed("validTo", draft, PromoCodeDraft::validTo);
        assertMalformed("usageLimit", draft, PromoCodeDraft::usageLimit);
        assertMalformed("minOrderAmount", draft, PromoCodeDraft::minOrderAmount);
        assertMalformed("active", draft, PromoCodeDraft::active);
    }

    @Test
    void aUsageLimitThatIsNotAnIntIsMalformed() {
        assertRefused("usageLimit", PromoCodeRequests.draft(Map.of("usageLimit", 1.5)).usageLimit());
        assertRefused("usageLimit", PromoCodeRequests.draft(Map.of("usageLimit", 3_000_000_000L)).usageLimit());
        assertRefused("usageLimit", PromoCodeRequests.draft(Map.of("usageLimit", new BigDecimal("100"))).usageLimit());
    }

    private static void assertMalformed(String name, PromoCodeDraft draft,
            Function<PromoCodeDraft, RequestField<?>> field) {
        CheckoutException e = assertThrows(CheckoutException.class, () -> field.apply(draft).orElse(name, null));
        assertEquals(name, e.detail());
    }

    private static void assertRefused(String name, RequestField<?> field) {
        CheckoutException e = assertThrows(CheckoutException.class, () -> field.required(name));
        assertEquals(name, e.detail());
    }
}
