package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class RequestFieldTest {

    @Test
    void aGivenFieldGivesItsValue() {
        assertEquals("x", RequestField.of("x").required("name"));
        assertEquals("x", RequestField.of("x").orElse("name", "fallback"));
    }

    @Test
    void anAbsentFieldIsRefusedWhenRequiredAndFallsBackOtherwise() {
        assertRefused("name", () -> RequestField.<String>absent().required("name"));
        assertEquals("fallback", RequestField.<String>absent().orElse("name", "fallback"));
    }

    @Test
    void aMalformedFieldIsAlwaysRefusedByItsName() {
        assertRefused("usageLimit", () -> RequestField.<Integer>malformed().required("usageLimit"));
        assertRefused("active", () -> RequestField.<Boolean>malformed().orElse("active", Boolean.TRUE));
    }

    @Test
    void anOptionalFieldIsItsValueOrEmptyAndAMalformedOneIsRefused() {
        assertEquals(Optional.of("x"), RequestField.of("x").optional("name"));
        assertEquals(Optional.empty(), RequestField.<String>absent().optional("name"));
        assertRefused("idempotencyKey", () -> RequestField.<String>malformed().optional("idempotencyKey"));
    }

    private static void assertRefused(String field, Runnable read) {
        CheckoutException e = assertThrows(CheckoutException.class, read::run);
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("VALIDATION", e.code());
        assertEquals(field, e.detail());
    }
}
