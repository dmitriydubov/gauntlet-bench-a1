package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.checkout.adapter.web.ApiViews.OrderView;
import com.example.checkout.domain.CartLine;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.Order;
import com.example.checkout.domain.Product;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

class OrderViewJsonTest {

    // Свойства конструктора здесь не идут первыми, а остальные сортируются по алфавиту: порядок ключей задаёт
    // только явный порядок представления, а не умолчания Jackson.
    private static final JsonMapper ALPHABETIC = JsonMapper.builder()
            .disable(MapperFeature.SORT_CREATOR_PROPERTIES_FIRST)
            .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .build();
    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);

    @Test
    void anOrderIsWrittenWithItsPromoCodeDiscountAndTotalInTheOrderOfTheApi() {
        JsonNode json = json(new Order("o1", "c1", List.of(new CartLine(TEA, 1)), Money.parse("1000.00"),
                Optional.of("SUMMER10"), Money.parse("100.00"), Money.parse("900.00"),
                Instant.parse("2027-07-15T09:00:00Z")));
        assertEquals(List.of("id", "cartId", "items", "subtotal", "promoCode", "discount", "total", "createdAt"),
                List.copyOf(json.propertyNames()));
        assertEquals("SUMMER10", json.get("promoCode").stringValue());
        assertEquals("1000.00", json.get("subtotal").stringValue());
        assertEquals("100.00", json.get("discount").stringValue());
        assertEquals("900.00", json.get("total").stringValue());
        assertEquals("2027-07-15T09:00:00Z", json.get("createdAt").stringValue());
    }

    @Test
    void anOrderWithoutAPromoCodeHasPromoCodeNull() {
        JsonNode json = json(new Order("o1", "c1", List.of(new CartLine(TEA, 1)), Money.parse("1000.00"),
                Optional.empty(), Money.ZERO, Money.parse("1000.00"), Instant.parse("2027-07-15T09:00:00Z")));
        assertTrue(json.has("promoCode"));
        assertTrue(json.get("promoCode").isNull());
        assertEquals("0.00", json.get("discount").stringValue());
    }

    private static JsonNode json(Order order) {
        return ALPHABETIC.readTree(ALPHABETIC.writeValueAsString(OrderView.of(order)));
    }
}
