package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.Product;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoReason;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PromoCodeUsageTest {

    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);
    private static final Instant MID_JULY = Instant.parse("2027-07-15T09:00:00Z");

    private final PromoCodeShelf shelf = new PromoCodeShelf();
    private final PromoCodeUsage usage = new PromoCodeUsage(shelf);

    @Test
    void anOrderWithoutAPromoCodeCountsNothing() {
        shelf.put(summer10(100, 0, Money.ZERO));
        usage.count(new OrderQuote(new PricedCart(tea(), Optional.empty(), Money.ZERO, Money.parse("1000.00")),
                MID_JULY));
        assertEquals(0, used("SUMMER10"));
    }

    @Test
    void anApplicablePromoCodeIsCountedOnceAndNoOtherCodeChanges() {
        shelf.put(summer10(100, 7, Money.ZERO));
        shelf.put(welcome());
        usage.count(quote("SUMMER10", MID_JULY));
        assertEquals(summer10(100, 8, Money.ZERO), shelf.find("SUMMER10").orElseThrow());
        assertEquals(welcome(), shelf.find("WELCOME").orElseThrow());
    }

    // Засчитывает применимость, а не размер скидки: применимый промокод со скидкой 0.00 тоже засчитывается.
    @Test
    void aPromoCodeWithAZeroDiscountIsCountedToo() {
        shelf.put(summer10(100, 0, Money.ZERO));
        CartSnapshot cart = tea();
        usage.count(new OrderQuote(new PricedCart(cart, Optional.of(new PromoCheck("SUMMER10", Optional.empty())),
                Money.ZERO, cart.subtotal()), MID_JULY));
        assertEquals(1, used("SUMMER10"));
    }

    // Проверка повторяется при засчёте по последней версии промокода, на дату момента заказа по Москве.
    @Test
    void aPromoCodeThatNoLongerAppliesIsRefusedAndStaysAsItWas() {
        shelf.put(summer10(3, 3, Money.ZERO));
        assertNotApplicable(PromoReason.USAGE_LIMIT_REACHED, () -> usage.count(quote("SUMMER10", MID_JULY)));
        assertEquals(summer10(3, 3, Money.ZERO), shelf.find("SUMMER10").orElseThrow());
        shelf.put(summer10(100, 0, Money.ZERO));
        assertNotApplicable(PromoReason.EXPIRED,
                () -> usage.count(quote("SUMMER10", Instant.parse("2027-08-31T21:00:00Z"))));
        usage.count(quote("SUMMER10", Instant.parse("2027-08-31T20:59:59Z")));
        assertEquals(1, used("SUMMER10"));
    }

    @Test
    void theMinimumIsComparedWithTheSumWithoutPromotionalItems() {
        shelf.put(summer10(100, 0, Money.parse("1000.01")));
        assertNotApplicable(PromoReason.MIN_ORDER_NOT_MET, () -> usage.count(quote("SUMMER10", MID_JULY)));
        shelf.put(summer10(100, 0, Money.parse("1000.00")));
        usage.count(quote("SUMMER10", MID_JULY));
        assertEquals(1, used("SUMMER10"));
    }

    @Test
    void aCodeMissingFromTheCatalogueIsUnknownAndNotAdded() {
        assertNotApplicable(PromoReason.UNKNOWN_CODE, () -> usage.count(quote("SUMMER10", MID_JULY)));
        assertEquals(Optional.empty(), shelf.find("SUMMER10"));
    }

    // Строгий лимит: из 32 одновременных засчётов успешны ровно usageLimit, остальные получают USAGE_LIMIT_REACHED.
    @ParameterizedTest
    @ValueSource(ints = {1, 5})
    void concurrentOrdersNeverCountMoreThanTheLimit(int limit) throws Exception {
        int orders = 32;
        shelf.put(summer10(limit, 0, Money.ZERO));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(orders);
        try {
            List<Future<Boolean>> results = IntStream.range(0, orders).<Callable<Boolean>>mapToObj(i -> () -> {
                start.await();
                usage.count(quote("SUMMER10", MID_JULY));
                return true;
            }).map(pool::submit).toList();
            start.countDown();
            int counted = 0;
            for (Future<Boolean> result : results) {
                counted += counted(result);
            }
            assertEquals(limit, counted);
            assertEquals(limit, used("SUMMER10"));
        } finally {
            pool.shutdownNow();
        }
    }

    private static int counted(Future<Boolean> result) throws InterruptedException {
        try {
            return result.get() ? 1 : 0;
        } catch (ExecutionException e) {
            CheckoutException refused = (CheckoutException) e.getCause();
            assertEquals(PromoReason.USAGE_LIMIT_REACHED.name(), refused.detail());
            return 0;
        }
    }

    private int used(String code) {
        return shelf.find(code).orElseThrow().usedCount();
    }

    private static void assertNotApplicable(PromoReason reason, Runnable count) {
        CheckoutException e = assertThrows(CheckoutException.class, count::run);
        assertEquals(CheckoutException.Kind.UNPROCESSABLE, e.kind());
        assertEquals("PROMO_NOT_APPLICABLE", e.code());
        assertEquals(reason.name(), e.detail());
    }

    private static OrderQuote quote(String code, Instant at) {
        CartSnapshot cart = tea();
        return new OrderQuote(new PricedCart(cart, Optional.of(new PromoCheck(code, Optional.empty())),
                Money.parse("100.00"), Money.parse("900.00")), at);
    }

    private static CartSnapshot tea() {
        Cart cart = new Cart("c1");
        return cart.add(TEA, 1);
    }

    private static PromoCode summer10(int limit, int used, Money minimum) {
        return new PromoCode("SUMMER10", PromoType.PERCENT, BigDecimal.TEN, LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), limit, used, minimum, true);
    }

    private static PromoCode welcome() {
        return new PromoCode("WELCOME", PromoType.FIXED, new BigDecimal("500.00"), LocalDate.parse("2027-01-01"),
                LocalDate.parse("2027-12-31"), 100, 4, Money.parse("1000.00"), true);
    }
}
