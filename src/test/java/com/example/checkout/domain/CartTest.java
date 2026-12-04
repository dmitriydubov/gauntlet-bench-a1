package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class CartTest {

    private static final Product TEA = new Product("TEA-1", "Tea", Money.parse("120.50"), false);
    private static final Product CUP = new Product("CUP-1", "Cup", Money.parse("300"), true);
    private static final Product SUGAR = new Product("SUGAR-1", "Sugar", Money.parse("0.75"), false);
    private static final LocalDate MIDSUMMER = LocalDate.parse("2027-07-15");
    private static final PromoCode SUMMER10 = promo("SUMMER10", "2027-08-31", "0.00");
    private static final PromoCode WELCOME = promo("WELCOME", "2027-12-31", "100.00");

    @Test
    void aNewCartIsEmpty() {
        Cart cart = new Cart("c1");
        assertEquals("c1", cart.id());
        assertTrue(cart.snapshot().lines().isEmpty());
        assertEquals(Money.ZERO, cart.subtotal());
        assertEquals(List.of(), cart.lines());
    }

    @Test
    void theSameProductAgainAddsToItsLine() {
        Cart cart = new Cart("c1");
        cart.add(TEA, 2);
        cart.add(CUP, 1);
        cart.add(TEA, 3);
        assertFalse(cart.snapshot().lines().isEmpty());
        assertEquals(List.of(new CartLine(TEA, 5), new CartLine(CUP, 1)), cart.lines());
        assertEquals(Money.parse("902.50"), cart.subtotal());
    }

    @Test
    void theEligibleSubtotalLeavesOutPromotionalProducts() {
        Cart cart = new Cart("c1");
        assertEquals(Money.ZERO, cart.eligibleSubtotal());
        cart.add(CUP, 2);
        assertEquals(Money.ZERO, cart.eligibleSubtotal());
        cart.add(TEA, 3);
        cart.add(SUGAR, 2);
        assertEquals(Money.parse("363.00"), cart.eligibleSubtotal());
        assertEquals(Money.parse("963.00"), cart.subtotal());
    }

    @Test
    void theLinesCannotBeChangedFromOutside() {
        Cart cart = new Cart("c1");
        cart.add(TEA, 1);
        assertThrows(UnsupportedOperationException.class, () -> cart.lines().clear());
    }

    @Test
    void aSnapshotHoldsTheLinesTheSumsAndThePromoCodeOfOneMoment() {
        Cart cart = new Cart("c1");
        assertEquals(new CartSnapshot("c1", List.of(), Money.ZERO, Money.ZERO, Optional.empty()), cart.snapshot());
        CartSnapshot added = cart.add(TEA, 2);
        cart.add(CUP, 1);
        assertEquals(new CartSnapshot("c1", List.of(new CartLine(TEA, 2)), Money.parse("241.00"),
                Money.parse("241.00"), Optional.empty()), added);
        assertEquals(new CartSnapshot("c1", List.of(new CartLine(TEA, 2), new CartLine(CUP, 1)),
                Money.parse("541.00"), Money.parse("241.00"), Optional.empty()), cart.snapshot());
    }

    @Test
    void anApplicableCodeIsPinnedInsteadOfThePreviousOne() {
        Cart cart = new Cart("c1");
        cart.add(TEA, 1);
        PromoCodePinning first = cart.pinPromoCode(WELCOME, MIDSUMMER);
        assertEquals(Optional.empty(), first.refusal());
        assertEquals(Optional.of("WELCOME"), first.cart().promoCode());
        PromoCodePinning second = cart.pinPromoCode(SUMMER10, MIDSUMMER);
        assertEquals(new PromoCodePinning(cart.snapshot(), Optional.empty()), second);
        assertEquals(Optional.of("SUMMER10"), cart.snapshot().promoCode());
    }

    // Проверка идёт по текущему составу корзины: у WELCOME минимум 100.00, а без акционных товаров — 0.75.
    @Test
    void aCodeThatDoesNotApplyLeavesThePinnedCodeAsItWas() {
        Cart cart = new Cart("c1");
        cart.add(SUGAR, 1);
        cart.pinPromoCode(SUMMER10, MIDSUMMER);
        PromoCodePinning refused = cart.pinPromoCode(WELCOME, MIDSUMMER);
        assertEquals(Optional.of(PromoReason.MIN_ORDER_NOT_MET), refused.refusal());
        assertEquals(Optional.of("SUMMER10"), refused.cart().promoCode());
        assertEquals(Optional.of("SUMMER10"), cart.snapshot().promoCode());
    }

    // Тот же код, срок которого вышел, проверяется заново и отклоняется, а не принимается как уже закреплённый.
    @Test
    void thePinnedCodeIsCheckedAgainWhenItIsAppliedOnceMore() {
        Cart cart = new Cart("c1");
        cart.add(TEA, 1);
        cart.pinPromoCode(SUMMER10, MIDSUMMER);
        PromoCodePinning again = cart.pinPromoCode(SUMMER10, LocalDate.parse("2027-09-01"));
        assertEquals(Optional.of(PromoReason.EXPIRED), again.refusal());
        assertEquals(Optional.of("SUMMER10"), cart.snapshot().promoCode());
    }

    @Test
    void aCartWithOnlyPromotionalProductsTakesNoCode() {
        Cart cart = new Cart("c1");
        cart.add(CUP, 1);
        assertEquals(Optional.of(PromoReason.NO_ELIGIBLE_ITEMS), cart.pinPromoCode(SUMMER10, MIDSUMMER).refusal());
        assertEquals(Optional.empty(), cart.snapshot().promoCode());
    }

    @Test
    void unpinningLeavesTheCartWithoutACodeEvenWhenItHadNone() {
        Cart cart = new Cart("c1");
        cart.add(TEA, 1);
        assertEquals(cart.snapshot(), cart.unpinPromoCode());
        cart.pinPromoCode(SUMMER10, MIDSUMMER);
        CartSnapshot unpinned = cart.unpinPromoCode();
        assertEquals(Optional.empty(), unpinned.promoCode());
        assertEquals(List.of(new CartLine(TEA, 1)), unpinned.lines());
        assertEquals(Optional.empty(), cart.snapshot().promoCode());
    }

    // Добавления, закрепления и снятия идут из многих потоков сразу: ни одно добавление не теряется,
    // а суммы каждого снимка сходятся с его строками.
    @Test
    void concurrentChangesKeepEverySnapshotWhole() throws Exception {
        Cart cart = new Cart("c1");
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<CartSnapshot>> snapshots = new ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            snapshots.add(pool.submit(() -> cart.add(TEA, 1)));
            snapshots.add(pool.submit(() -> cart.add(CUP, 1)));
            snapshots.add(pool.submit(() -> cart.pinPromoCode(SUMMER10, MIDSUMMER).cart()));
            snapshots.add(pool.submit(cart::unpinPromoCode));
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
        for (Future<CartSnapshot> snapshot : snapshots) {
            assertWhole(snapshot.get());
        }
        assertEquals(List.of(new CartLine(TEA, 2000), new CartLine(CUP, 2000)), cart.lines());
    }

    private static void assertWhole(CartSnapshot snapshot) {
        Money subtotal = snapshot.lines().stream().map(CartLine::total).reduce(Money.ZERO, Money::plus);
        Money eligible = snapshot.lines().stream().filter(line -> !line.product().promotional())
                .map(CartLine::total).reduce(Money.ZERO, Money::plus);
        assertEquals(subtotal, snapshot.subtotal(), snapshot.toString());
        assertEquals(eligible, snapshot.eligibleSubtotal(), snapshot.toString());
    }

    private static PromoCode promo(String code, String validTo, String minimum) {
        return new PromoCode(code, PromoType.PERCENT, BigDecimal.TEN, LocalDate.parse("2027-06-01"),
                LocalDate.parse(validTo), 100, 0, Money.parse(minimum), true);
    }

    @Test
    void aLineCostsPriceTimesQuantity() {
        assertEquals(Money.parse("361.50"), new CartLine(TEA, 3).total());
    }

    @Test
    void anOrderKeepsItsOwnCopyOfTheLines() {
        List<CartLine> lines = new ArrayList<>(List.of(new CartLine(TEA, 1)));
        Order order = new Order("o1", "c1", lines, Money.parse("120.50"), Optional.empty(), Money.ZERO,
                Money.parse("120.50"), java.time.Instant.parse("2027-01-01T00:00:00Z"));
        lines.clear();
        assertEquals(1, order.lines().size());
    }
}
