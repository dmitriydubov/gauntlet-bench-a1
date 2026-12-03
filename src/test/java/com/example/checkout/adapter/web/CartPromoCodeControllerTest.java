package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.adapter.web.ApiViews.CartView;
import com.example.checkout.adapter.web.ApiViews.LineView;
import com.example.checkout.adapter.web.PromoViews.PromoCheckView;
import com.example.checkout.application.CartPromoCodeService;
import com.example.checkout.application.CartRepository;
import com.example.checkout.application.CheckoutException;
import com.example.checkout.application.PromoCodeService;
import com.example.checkout.domain.Cart;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.Product;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CartPromoCodeControllerTest {

    private static final Map<String, Object> SUMMER10 = Map.of("code", "summer10", "type", "PERCENT", "value", "10",
            "validFrom", "2027-06-01", "validTo", "2027-08-31", "usageLimit", 100);

    private final CartRepository carts = new InMemoryCartRepository();
    private final PromoCodeService promoCodes = new PromoCodeService(new InMemoryPromoCodeRepository());
    private final CartPromoCodeController controller = new CartPromoCodeController(new CartPromoCodeService(carts,
            promoCodes, Clock.fixed(Instant.parse("2027-07-15T09:00:00Z"), ZoneOffset.UTC)));

    @Test
    void aCodeIsAppliedAndRemovedWithTheCartInTheReply() {
        new PromoCodeController(promoCodes).create(SUMMER10);
        Cart cart = new Cart("cart-1");
        cart.add(new Product("TEA-1000", "Tea", Money.parse("1000.00"), false), 1);
        carts.save(cart);
        List<LineView> tea = List.of(new LineView("TEA-1000", "Tea", "1000.00", 1, "1000.00", false));
        assertEquals(new CartView("cart-1", tea, "1000.00", "1000.00",
                Optional.of(new PromoCheckView("SUMMER10", true, Optional.empty())), "100.00", "900.00"),
                controller.apply("cart-1", Map.of("code", " summer10 ")));
        assertEquals(new CartView("cart-1", tea, "1000.00", "1000.00", Optional.empty(), "0.00", "1000.00"),
                controller.remove("cart-1"));
    }

    // Код проверяется раньше корзины: несуществующая корзина при пустом теле — тоже 400 с полем code.
    @Test
    void aRequestWithoutATextCodeIsRefusedByTheField() {
        Map<String, Object> nullCode = new HashMap<>();
        nullCode.put("code", null);
        assertRefusedByCode(() -> controller.apply("none", null));
        assertRefusedByCode(() -> controller.apply("none", Map.of()));
        assertRefusedByCode(() -> controller.apply("none", nullCode));
        assertRefusedByCode(() -> controller.apply("none", Map.of("code", 1234)));
        assertRefusedByCode(() -> controller.apply("none", Map.of("code", "   ")));
    }

    private static void assertRefusedByCode(Runnable request) {
        CheckoutException e = assertThrows(CheckoutException.class, request::run);
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("code", e.detail());
    }
}
