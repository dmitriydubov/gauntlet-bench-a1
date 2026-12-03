package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.adapter.web.PromoViews.PromoCheckView;
import com.example.checkout.adapter.web.PromoViews.PromoCodeView;
import com.example.checkout.application.CartRepository;
import com.example.checkout.application.CheckoutException;
import com.example.checkout.application.PromoCheckService;
import com.example.checkout.application.PromoCodeService;
import com.example.checkout.domain.Cart;
import com.example.checkout.domain.PromoReason;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PromoControllersTest {

    private static final Map<String, Object> SUMMER10 = Map.of("code", "summer10", "type", "PERCENT", "value", "10",
            "validFrom", "2027-06-01", "validTo", "2027-08-31", "usageLimit", 100);

    private final CartRepository carts = new InMemoryCartRepository();
    private final PromoCodeService promoCodes = new PromoCodeService(new InMemoryPromoCodeRepository());
    private final PromoCodeController promoCodeController = new PromoCodeController(promoCodes);
    private final PromoCheckController promoCheckController = new PromoCheckController(new PromoCheckService(carts,
            promoCodes, Clock.fixed(Instant.parse("2027-07-15T09:00:00Z"), ZoneOffset.UTC)));

    @Test
    void aPromoCodeIsCreatedAndRead() {
        PromoCodeView created = promoCodeController.create(SUMMER10);
        assertEquals(new PromoCodeView("SUMMER10", "PERCENT", "10", "2027-06-01", "2027-08-31", 100, 0, "0.00", true),
                created);
        assertEquals(created, promoCodeController.get(" summer10 "));
    }

    @Test
    void aRequestOfTheWrongKindIsRefusedByTheField() {
        CheckoutException e = assertThrows(CheckoutException.class,
                () -> promoCodeController.create(Map.of("code", 2027)));
        assertEquals("code", e.detail());
    }

    @Test
    void aPromoCodeIsCheckedAgainstACart() {
        promoCodeController.create(SUMMER10);
        Cart cart = new Cart("c1");
        carts.save(cart);
        assertEquals(new PromoCheckView("SUMMER10", false, Optional.of(PromoReason.NO_ELIGIBLE_ITEMS)),
                promoCheckController.check("c1", " summer10 "));
    }
}
