package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.checkout.adapter.web.ApiViews.CartView;
import com.example.checkout.adapter.web.PromoViews.PromoCheckView;
import com.example.checkout.domain.PromoReason;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

class CartViewJsonTest {

    // Свойства конструктора здесь не идут первыми, а остальные сортируются по алфавиту: порядок ключей задаёт
    // только явный порядок представлений, а не умолчания Jackson.
    private static final JsonMapper ALPHABETIC = JsonMapper.builder()
            .disable(MapperFeature.SORT_CREATOR_PROPERTIES_FIRST)
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .build();

    @Test
    void aCartIsWrittenWithItsKeysInTheOrderOfTheApi() {
        CartView cart = new CartView("c1", List.of(), "1000.00", "1000.00",
                Optional.of(new PromoCheckView("SUMMER10", false, Optional.of(PromoReason.EXPIRED))), "0.00",
                "1000.00");
        JsonNode json = ALPHABETIC.readTree(ALPHABETIC.writeValueAsString(cart));
        assertEquals(List.of("id", "items", "subtotal", "eligibleSubtotal", "promo", "discount", "total"),
                List.copyOf(json.propertyNames()));
        assertEquals(List.of("code", "applicable", "reason"), List.copyOf(json.get("promo").propertyNames()));
        assertEquals("EXPIRED", json.get("promo").get("reason").stringValue());
    }

    @Test
    void aCartWithoutAPromoCodeHasPromoNull() {
        CartView cart = new CartView("c1", List.of(), "0.00", "0.00", Optional.empty(), "0.00", "0.00");
        JsonNode json = ALPHABETIC.readTree(ALPHABETIC.writeValueAsString(cart));
        assertEquals(true, json.has("promo"));
        assertEquals(true, json.get("promo").isNull());
    }
}
