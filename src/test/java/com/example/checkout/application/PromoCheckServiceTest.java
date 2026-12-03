package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.domain.Cart;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.Product;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoReason;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PromoCheckServiceTest {

    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);
    private static final Product MUG = new Product("MUG-500", "Mug", Money.parse("500.00"), true);

    private final CartRepository carts = new InMemoryCartRepository();
    private final PromoCodeService promoCodes = new PromoCodeService(new InMemoryPromoCodeRepository());

    @Test
    void aPromoCodeThatHoldsAppliesAndIsEchoedInUpperCase() {
        promoCodes.create(new PromoCodeForm().draft());
        Cart cart = cart(TEA);
        assertEquals(new PromoCheck("SUMMER10", Optional.empty()), checks("2027-07-15T09:00:00Z").check(cart.id(), " Summer10 "));
    }

    @ParameterizedTest
    @CsvSource({"winter20, WINTER20", "' ab ', AB"})
    void anUnknownCodeIsReportedAsSuchWithTheCodeAsked(String code, String echoed) {
        Cart cart = cart();
        assertEquals(new PromoCheck(echoed, Optional.of(PromoReason.UNKNOWN_CODE)),
                checks("2027-07-15T09:00:00Z").check(cart.id(), code));
    }

    @ParameterizedTest
    @CsvSource({"2027-08-31T20:59:00Z, ''", "2027-08-31T21:00:00Z, EXPIRED", "2027-05-31T20:59:00Z, NOT_STARTED",
        "2027-05-31T21:00:00Z, ''"})
    void theDatesAreTakenInMoscow(String now, String reason) {
        promoCodes.create(new PromoCodeForm().draft());
        Cart cart = cart(TEA);
        Optional<PromoReason> expected = Optional.of(reason).filter(name -> !name.isEmpty()).map(PromoReason::valueOf);
        assertEquals(expected, checks(now).check(cart.id(), "SUMMER10").reason());
    }

    @Test
    void aCodeOfOtherLettersIsUnknownEvenWhenItsUpperCaseIsLatin() {
        PromoCodeForm form = new PromoCodeForm();
        form.code = RequestField.of("SUMMIT10");
        promoCodes.create(form.draft());
        Cart cart = cart(TEA);
        assertEquals(new PromoCheck("SUMMIT10", Optional.of(PromoReason.UNKNOWN_CODE)),
                checks("2027-07-15T09:00:00Z").check(cart.id(), "summıt10"));
    }

    @Test
    void promotionalProductsDoNotCountTowardsTheMinimum() {
        promoCodes.create(new PromoCodeForm().draft());
        Cart onlyMug = cart(MUG);
        Cart mugAndTea = cart(MUG, TEA);
        PromoCheckService checks = checks("2027-07-15T09:00:00Z");
        assertEquals(Optional.of(PromoReason.NO_ELIGIBLE_ITEMS), checks.check(onlyMug.id(), "SUMMER10").reason());
        assertEquals(Optional.empty(), checks.check(mugAndTea.id(), "SUMMER10").reason());
    }

    @Test
    void anUnknownCartIsNotFound() {
        CheckoutException e = assertThrows(CheckoutException.class,
                () -> checks("2027-07-15T09:00:00Z").check("no-such-cart", "SUMMER10"));
        assertEquals(CheckoutException.Kind.NOT_FOUND, e.kind());
        assertEquals("cart no-such-cart", e.detail());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void anEmptyCodeIsRefusedBeforeTheCartIsLookedFor(String code) {
        CheckoutException e = assertThrows(CheckoutException.class,
                () -> checks("2027-07-15T09:00:00Z").check("no-such-cart", code));
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("code", e.detail());
    }

    private PromoCheckService checks(String now) {
        return new PromoCheckService(carts, promoCodes, Clock.fixed(Instant.parse(now), ZoneOffset.UTC));
    }

    private Cart cart(Product... products) {
        Cart cart = new Cart("cart-" + products.length + "-" + System.nanoTime());
        for (Product product : products) {
            cart.add(product, 1);
        }
        carts.save(cart);
        return cart;
    }
}
