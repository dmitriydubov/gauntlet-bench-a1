package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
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
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OrderPricingTest {

    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);
    private static final Product MUG = new Product("MUG-500", "Mug", Money.parse("500.00"), true);
    private static final String MID_JULY = "2027-07-15T09:00:00Z";

    private final CartRepository carts = new InMemoryCartRepository();
    private final PromoCodeShelf shelf = new PromoCodeShelf();

    @Test
    void aCartWithoutAPromoCodeIsQuotedAtItsSubtotalAtTheMomentOfTheClock() {
        Cart cart = cart("c1", false);
        OrderQuote quote = pricing(MID_JULY).quote("c1");
        assertEquals(new PricedCart(cart.snapshot(), Optional.empty(), Money.ZERO, Money.parse("1500.00")),
                quote.priced());
        assertEquals(Instant.parse(MID_JULY), quote.at());
    }

    @Test
    void theQuoteTakesTheDiscountOfThePinnedPromoCodeAsTheCartDoes() {
        shelf.put(summer10(100, 0, Money.ZERO, true));
        Cart cart = cart("c1", true);
        PricedCart priced = pricing(MID_JULY).quote("c1").priced();
        assertEquals(new PricedCart(cart.snapshot(), Optional.of(new PromoCheck("SUMMER10", Optional.empty())),
                Money.parse("100.00"), Money.parse("1400.00")), priced);
    }

    @Test
    void anUnknownCartIsNotFound() {
        CheckoutException e = assertThrows(CheckoutException.class, () -> pricing(MID_JULY).quote("none"));
        assertEquals(CheckoutException.Kind.NOT_FOUND, e.kind());
        assertEquals("cart none", e.detail());
    }

    @Test
    void anEmptyCartIsRefusedWithItsId() {
        carts.save(new Cart("c1"));
        CheckoutException e = assertThrows(CheckoutException.class, () -> pricing(MID_JULY).quote("c1"));
        assertEquals(CheckoutException.Kind.UNPROCESSABLE, e.kind());
        assertEquals("EMPTY_CART", e.code());
        assertEquals("c1", e.detail());
    }

    // Промокод в справочнике мог измениться после закрепления: применимость проверяется на момент заказа.
    @ParameterizedTest
    @CsvSource({
        "2027-08-31T21:00:00Z, 100, 0, 0, true, EXPIRED",
        "2027-05-31T20:59:00Z, 100, 0, 0, true, NOT_STARTED",
        "2027-07-15T09:00:00Z, 3, 3, 0, true, USAGE_LIMIT_REACHED",
        "2027-07-15T09:00:00Z, 100, 0, 0, false, INACTIVE",
        "2027-07-15T09:00:00Z, 100, 0, 1000.01, true, MIN_ORDER_NOT_MET"
    })
    void aPinnedPromoCodeThatDoesNotApplyNowRefusesTheOrder(String now, int limit, int used, String minimum,
            boolean active, PromoReason reason) {
        cart("c1", true);
        shelf.put(summer10(limit, used, Money.parse(minimum), active));
        assertNotApplicable(reason, () -> pricing(now).quote("c1"));
    }

    @Test
    void aPinnedCodeMissingFromTheCatalogueIsUnknown() {
        cart("c1", true);
        assertNotApplicable(PromoReason.UNKNOWN_CODE, () -> pricing(MID_JULY).quote("c1"));
    }

    // Часы читаются один раз: момент заказа и дата применимости — из одного чтения. Второе чтение здесь дало бы
    // 1 сентября по Москве, и промокод был бы уже не применим.
    @Test
    void theClockIsReadOnceForTheDateOfThePromoCodeAndTheMomentOfTheOrder() {
        shelf.put(summer10(100, 0, Money.ZERO, true));
        cart("c1", true);
        Clock clock = steppingClock("2027-08-31T20:59:59.999Z", "2027-08-31T21:00:00Z");
        OrderQuote quote = new OrderPricing(carts, prices(clock), clock).quote("c1");
        assertEquals(Money.parse("100.00"), quote.priced().discount());
        assertEquals(Instant.parse("2027-08-31T20:59:59.999Z"), quote.at());
    }

    // Пока идёт оценка, в корзину добавляют товар: строки, суммы и скидка одной оценки — из одного снимка.
    @Test
    void theQuoteIsOneSnapshotOfTheCartWhileItemsAreAdded() throws Exception {
        shelf.put(summer10(100, 0, Money.ZERO, true));
        Cart cart = cart("c1", true);
        OrderPricing pricing = pricing(MID_JULY);
        AtomicBoolean adding = new AtomicBoolean(true);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> adders = List.of(pool.submit(() -> addWhile(adding, cart, TEA)),
                    pool.submit(() -> addWhile(adding, cart, MUG)));
            for (int i = 0; i < 300; i++) {
                assertConsistent(pricing.quote("c1").priced());
            }
            adding.set(false);
            for (Future<?> adder : adders) {
                adder.get();
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static void addWhile(AtomicBoolean adding, Cart cart, Product product) {
        while (adding.get()) {
            cart.add(product, 1);
        }
    }

    private static void assertConsistent(PricedCart priced) {
        List<CartLine> lines = priced.cart().lines();
        Money sum = lines.stream().map(CartLine::total).reduce(Money.ZERO, Money::plus);
        Money eligible = lines.stream().filter(line -> !line.product().promotional()).map(CartLine::total)
                .reduce(Money.ZERO, Money::plus);
        assertEquals(sum, priced.cart().subtotal());
        assertEquals(eligible, priced.cart().eligibleSubtotal());
        assertEquals(priced.cart().subtotal().minus(priced.discount()), priced.total());
        assertTrue(priced.discount().isPositive());
    }

    private static void assertNotApplicable(PromoReason reason, Runnable order) {
        CheckoutException e = assertThrows(CheckoutException.class, order::run);
        assertEquals(CheckoutException.Kind.UNPROCESSABLE, e.kind());
        assertEquals("PROMO_NOT_APPLICABLE", e.code());
        assertEquals(reason.name(), e.detail());
    }

    private Cart cart(String id, boolean pinned) {
        Cart cart = new Cart(id);
        cart.add(TEA, 1);
        cart.add(MUG, 1);
        if (pinned) {
            cart.pinPromoCode(summer10(100, 0, Money.ZERO, true), LocalDate.parse("2027-07-15"));
        }
        carts.save(cart);
        return cart;
    }

    private OrderPricing pricing(String now) {
        Clock clock = Clock.fixed(Instant.parse(now), ZoneOffset.UTC);
        return new OrderPricing(carts, prices(clock), clock);
    }

    private CartPrices prices(Clock clock) {
        return new CartPrices(new PromoCodeService(shelf), clock);
    }

    private static PromoCode summer10(int limit, int used, Money minimum, boolean active) {
        return new PromoCode("SUMMER10", PromoType.PERCENT, BigDecimal.TEN, LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), limit, used, minimum, active);
    }

    /**
     * Часы, которые при каждом чтении отдают следующий момент из списка.
     */
    private static Clock steppingClock(String... moments) {
        Iterator<Instant> next = Arrays.stream(moments).map(Instant::parse).iterator();
        return new Clock() {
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
                return next.next();
            }
        };
    }
}
