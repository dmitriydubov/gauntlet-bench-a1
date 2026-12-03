package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CartPricingTest {

    private static final LocalDate MIDSUMMER = LocalDate.parse("2027-07-15");
    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);
    private static final Product MUG = new Product("MUG-500", "Mug", Money.parse("500.00"), true);
    private static final PromoCode SUMMER10 = new PromoCode("SUMMER10", PromoType.PERCENT, BigDecimal.TEN,
            LocalDate.parse("2027-06-01"), LocalDate.parse("2027-08-31"), 100, 0, Money.parse("1000.00"), true);

    @Test
    void aCartWithoutAPromoCodeHasNoDiscount() {
        CartSnapshot cart = cartOf(Optional.empty());
        PricedCart priced = CartPricing.price(cart, Optional.empty(), MIDSUMMER);
        assertSame(cart, priced.cart());
        assertEquals(Optional.empty(), priced.promo());
        assertEquals(Money.ZERO, priced.discount());
        assertEquals(Money.parse("1500.00"), priced.total());
    }

    @Test
    void anApplicablePinnedCodeGivesItsDiscount() {
        PricedCart priced = CartPricing.price(cartOf(Optional.of("SUMMER10")), Optional.of(SUMMER10), MIDSUMMER);
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.empty())), priced.promo());
        assertEquals(Money.parse("100.00"), priced.discount());
        assertEquals(Money.parse("1400.00"), priced.total());
    }

    // Срок вышел: промокод остаётся закреплённым с причиной, скидка — 0.00, к оплате — вся сумма.
    @Test
    void aPinnedCodeThatNoLongerAppliesStaysWithItsReasonAndGivesNoDiscount() {
        PricedCart priced = CartPricing.price(cartOf(Optional.of("SUMMER10")), Optional.of(SUMMER10),
                LocalDate.parse("2027-09-01"));
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.of(PromoReason.EXPIRED))), priced.promo());
        assertEquals(Money.ZERO, priced.discount());
        assertEquals(Money.parse("1500.00"), priced.total());
    }

    // Сумма без акционных товаров стала меньше минимума промокода — та же картина, причина MIN_ORDER_NOT_MET.
    @Test
    void aPinnedCodeIsCheckedAgainstTheLinesOfTheSnapshot() {
        CartSnapshot onlyMug = new CartSnapshot("c1", List.of(new CartLine(MUG, 1)), Money.parse("500.00"),
                Money.ZERO, Optional.of("SUMMER10"));
        PricedCart priced = CartPricing.price(onlyMug, Optional.of(SUMMER10), MIDSUMMER);
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.of(PromoReason.NO_ELIGIBLE_ITEMS))),
                priced.promo());
        assertEquals(Money.ZERO, priced.discount());
        assertEquals(Money.parse("500.00"), priced.total());
    }

    // Промокода закреплённого кода больше нет в справочнике: UNKNOWN_CODE, а не отказ всего ответа.
    @Test
    void aPinnedCodeMissingFromTheCatalogueIsUnknownAndGivesNoDiscount() {
        PricedCart priced = CartPricing.price(cartOf(Optional.of("SUMMER10")), Optional.empty(), MIDSUMMER);
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.of(PromoReason.UNKNOWN_CODE))), priced.promo());
        assertEquals(Money.ZERO, priced.discount());
        assertEquals(Money.parse("1500.00"), priced.total());
    }

    @Test
    void aPromoCodeGivesNoDiscountToACartItIsNotPinnedTo() {
        PricedCart priced = CartPricing.price(cartOf(Optional.empty()), Optional.of(SUMMER10), MIDSUMMER);
        assertEquals(Optional.empty(), priced.promo());
        assertEquals(Money.ZERO, priced.discount());
        assertEquals(Money.parse("1500.00"), priced.total());
    }

    // Промокод другого кода не годится для закреплённого: скидки по нему нет, закреплённый код — UNKNOWN_CODE.
    @Test
    void aPromoCodeOfAnotherCodeGivesNoDiscountToThePinnedOne() {
        PromoCode welcome = new PromoCode("WELCOME", PromoType.FIXED, new BigDecimal("500.00"),
                LocalDate.parse("2027-01-01"), LocalDate.parse("2027-12-31"), 100, 0, Money.ZERO, true);
        PricedCart priced = CartPricing.price(cartOf(Optional.of("SUMMER10")), Optional.of(welcome), MIDSUMMER);
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.of(PromoReason.UNKNOWN_CODE))), priced.promo());
        assertEquals(Money.ZERO, priced.discount());
        assertEquals(Money.parse("1500.00"), priced.total());
    }

    private static CartSnapshot cartOf(Optional<String> promoCode) {
        Cart cart = new Cart("c1");
        cart.add(TEA, 1);
        CartSnapshot withLines = cart.add(MUG, 1);
        return new CartSnapshot(withLines.id(), withLines.lines(), withLines.subtotal(), withLines.eligibleSubtotal(),
                promoCode);
    }
}
