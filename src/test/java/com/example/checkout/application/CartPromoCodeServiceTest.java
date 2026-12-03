package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartLine;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.Product;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoReason;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CartPromoCodeServiceTest {

    private static final String MIDSUMMER = "2027-07-15T09:00:00Z";
    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);
    private static final Product MUG = new Product("MUG-500", "Mug", Money.parse("500.00"), true);
    private static final PromoCode SUMMER10 = promo("SUMMER10", PromoType.PERCENT, "10", 0);
    private static final PromoCode WELCOME = promo("WELCOME", PromoType.FIXED, "500.00", 0);

    private final RecordingCartRepository carts = new RecordingCartRepository();
    private final PromoCodeShelf shelf = new PromoCodeShelf();

    @Test
    void anApplicableCodeIsPinnedAndTheCartIsPricedWithIt() {
        shelf.put(SUMMER10);
        Cart cart = cart("c1", TEA, MUG);
        PricedCart priced = service(MIDSUMMER).apply("c1", " summer10 ");
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.empty())), priced.promo());
        assertEquals(List.of(new CartLine(TEA, 1), new CartLine(MUG, 1)), priced.cart().lines());
        assertEquals(Money.parse("100.00"), priced.discount());
        assertEquals(Money.parse("1400.00"), priced.total());
        assertEquals(Optional.of("SUMMER10"), cart.snapshot().promoCode());
        assertEquals(Optional.of("SUMMER10"), carts.saved().getLast().promoCode());
    }

    @Test
    void anotherApplicableCodeReplacesThePinnedOne() {
        shelf.put(SUMMER10);
        shelf.put(WELCOME);
        Cart cart = cart("c1", TEA);
        CartPromoCodeService service = service(MIDSUMMER);
        service.apply("c1", "WELCOME");
        PricedCart priced = service.apply("c1", "summer10");
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.empty())), priced.promo());
        assertEquals(Money.parse("100.00"), priced.discount());
        assertEquals(Optional.of("SUMMER10"), cart.snapshot().promoCode());
    }

    // Отказ не меняет корзину: прежний промокод остаётся закреплённым.
    @Test
    void aCodeThatDoesNotApplyIsRefusedWithItsReasonAndTheCartKeepsItsCode() {
        shelf.put(SUMMER10);
        shelf.put(promo("BIG2000", PromoType.FIXED, "500.00", 0, "2000.00"));
        Cart cart = cart("c1", TEA);
        CartPromoCodeService service = service(MIDSUMMER);
        service.apply("c1", "SUMMER10");
        assertRefused("MIN_ORDER_NOT_MET", () -> service.apply("c1", "BIG2000"));
        assertEquals(Optional.of("SUMMER10"), cart.snapshot().promoCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"winter20", "ab", "ſummer10"})
    void anUnknownCodeOrACodeOfTheWrongFormatIsRefusedAsUnknown(String code) {
        shelf.put(SUMMER10);
        Cart cart = cart("c1", TEA);
        assertRefused("UNKNOWN_CODE", () -> service(MIDSUMMER).apply("c1", code));
        assertEquals(Optional.empty(), cart.snapshot().promoCode());
    }

    // Применение проверяет и лимит использований, хотя в справочнике без заказов usedCount всегда 0.
    @Test
    void aCodeUsedUpToItsLimitIsRefused() {
        shelf.put(promo("USEDUP", PromoType.PERCENT, "10", 100));
        cart("c1", TEA);
        assertRefused("USAGE_LIMIT_REACHED", () -> service(MIDSUMMER).apply("c1", "USEDUP"));
    }

    // Применение не засчитывает использование: справочник не меняется, usedCount растёт только при заказе.
    @Test
    void applyingACodeDoesNotChangeTheCatalogue() {
        shelf.put(SUMMER10);
        cart("c1", TEA);
        service(MIDSUMMER).apply("c1", "SUMMER10");
        assertEquals(0, shelf.additions());
        assertEquals(Optional.of(SUMMER10), shelf.find("SUMMER10"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void anEmptyCodeIsRefusedBeforeTheCartIsLookedFor(String code) {
        CheckoutException e = assertThrows(CheckoutException.class, () -> service(MIDSUMMER).apply("none", code));
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("code", e.detail());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SUMMER10", "winter20", "ab"})
    void anUnknownCartIsNotFoundBeforeTheCodeIsChecked(String code) {
        shelf.put(SUMMER10);
        CheckoutException e = assertThrows(CheckoutException.class, () -> service(MIDSUMMER).apply("none", code));
        assertEquals(CheckoutException.Kind.NOT_FOUND, e.kind());
        assertEquals("cart none", e.detail());
    }

    // Часы переходят полночь по Москве между вызовами: проверка и цена берут одну дату — 31 августа.
    @Test
    void theCheckAndThePriceTakeOneDate() {
        shelf.put(SUMMER10);
        cart("c1", TEA);
        Clock midnight = new TickingClock(Instant.parse("2027-08-31T20:59:59Z"), Instant.parse("2027-08-31T21:00:00Z"));
        PricedCart priced = new CartPromoCodeService(carts, new PromoCodeService(shelf), midnight).apply("c1", "SUMMER10");
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.empty())), priced.promo());
        assertEquals(Money.parse("100.00"), priced.discount());
    }

    @Test
    void codesArePinnedToTheirOwnCarts() {
        shelf.put(SUMMER10);
        Cart first = cart("c1", TEA);
        Cart second = cart("c2", TEA);
        CartPromoCodeService service = service(MIDSUMMER);
        service.apply("c1", "SUMMER10");
        assertEquals(Optional.empty(), second.snapshot().promoCode());
        service.apply("c2", "SUMMER10");
        service.remove("c2");
        assertEquals(Optional.of("SUMMER10"), first.snapshot().promoCode());
        assertEquals(Optional.empty(), second.snapshot().promoCode());
    }

    @Test
    void removingTheCodeLeavesTheCartWithoutDiscount() {
        shelf.put(SUMMER10);
        Cart cart = cart("c1", TEA, MUG);
        CartPromoCodeService service = service(MIDSUMMER);
        service.apply("c1", "SUMMER10");
        PricedCart priced = service.remove("c1");
        assertEquals(Optional.empty(), priced.promo());
        assertEquals(Money.ZERO, priced.discount());
        assertEquals(Money.parse("1500.00"), priced.total());
        assertEquals(Optional.empty(), cart.snapshot().promoCode());
        assertEquals(Optional.empty(), carts.saved().getLast().promoCode());
    }

    // Промокод с вышедшим сроком снимается так же, как применимый.
    @Test
    void aCodeThatNoLongerAppliesIsRemovedToo() {
        shelf.put(SUMMER10);
        cart("c1", TEA);
        service(MIDSUMMER).apply("c1", "SUMMER10");
        PricedCart priced = service("2027-09-01T09:00:00Z").remove("c1");
        assertEquals(Optional.empty(), priced.promo());
        assertEquals(Money.parse("1000.00"), priced.total());
    }

    @Test
    void removingFromAnUnknownCartIsNotFound() {
        CheckoutException e = assertThrows(CheckoutException.class, () -> service(MIDSUMMER).remove("none"));
        assertEquals(CheckoutException.Kind.NOT_FOUND, e.kind());
        assertEquals("cart none", e.detail());
    }

    private CartPromoCodeService service(String now) {
        return new CartPromoCodeService(carts, new PromoCodeService(shelf),
                Clock.fixed(Instant.parse(now), ZoneOffset.UTC));
    }

    private Cart cart(String id, Product... products) {
        Cart cart = new Cart(id);
        for (Product product : products) {
            cart.add(product, 1);
        }
        carts.save(cart);
        return cart;
    }

    private static void assertRefused(String reason, Runnable request) {
        CheckoutException e = assertThrows(CheckoutException.class, request::run);
        assertEquals(CheckoutException.Kind.UNPROCESSABLE, e.kind());
        assertEquals("PROMO_NOT_APPLICABLE", e.code());
        assertEquals(reason, e.detail());
    }

    private static PromoCode promo(String code, PromoType type, String value, int used) {
        return promo(code, type, value, used, "0.00");
    }

    private static PromoCode promo(String code, PromoType type, String value, int used, String minimum) {
        return new PromoCode(code, type, new BigDecimal(value), LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), 100, used, Money.parse(minimum), true);
    }

    /**
     * Часы, которые при каждом вызове отдают следующий момент из списка, а после последнего стоят на нём.
     */
    private static final class TickingClock extends Clock {

        private final ConcurrentLinkedQueue<Instant> moments;
        private final Instant last;

        TickingClock(Instant... moments) {
            this.moments = new ConcurrentLinkedQueue<>(List.of(moments));
            this.last = moments[moments.length - 1];
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Optional.ofNullable(moments.poll()).orElse(last);
        }
    }
}
