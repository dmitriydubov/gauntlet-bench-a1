package com.example.checkout.adapter.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.checkout.domain.Money;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class InMemoryPromoCodeRepositoryTest {

    private final InMemoryPromoCodeRepository promoCodes = new InMemoryPromoCodeRepository();

    @Test
    void aPromoCodeIsAddedOnceAndFoundByItsCode() {
        PromoCode first = promo("10");
        assertTrue(promoCodes.add(first));
        assertFalse(promoCodes.add(promo("25")));
        assertEquals(Optional.of(first), promoCodes.find("SUMMER10"));
        assertEquals(Optional.empty(), promoCodes.find("WINTER20"));
    }

    @Test
    void ofManyRequestsForOneCodeAtOnceExactlyOneAddsIt() throws Exception {
        int requests = 16;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        try {
            List<Callable<Boolean>> adds = IntStream.range(0, requests).<Callable<Boolean>>mapToObj(i -> () -> {
                start.await();
                return promoCodes.add(promo(String.valueOf(i + 1)));
            }).toList();
            List<Future<Boolean>> results = adds.stream().map(pool::submit).toList();
            start.countDown();
            long added = 0;
            for (Future<Boolean> result : results) {
                added += result.get() ? 1 : 0;
            }
            assertEquals(1, added);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void anUpdateReplacesThePromoCodeWithTheResultOfTheChange() {
        promoCodes.add(promo("10"));
        promoCodes.add(other());
        assertEquals(Optional.of(promo("25")), promoCodes.update("SUMMER10", found -> promo("25")));
        assertEquals(Optional.of(promo("25")), promoCodes.find("SUMMER10"));
        assertEquals(Optional.of(other()), promoCodes.find("WINTER20"));
    }

    @Test
    void anUpdateOfAMissingCodeChangesNothing() {
        assertEquals(Optional.empty(), promoCodes.update("SUMMER10", found -> promo("25")));
        assertEquals(Optional.empty(), promoCodes.find("SUMMER10"));
    }

    // Отказ внутри изменения выходит наружу тем же исключением, и промокод остаётся прежним.
    @Test
    void aChangeThatThrowsLeavesThePromoCodeAsItWas() {
        promoCodes.add(promo("10"));
        IllegalStateException refused = new IllegalStateException("refused");
        assertSame(refused, assertThrows(IllegalStateException.class, () -> promoCodes.update("SUMMER10", found -> {
            throw refused;
        })));
        assertEquals(Optional.of(promo("10")), promoCodes.find("SUMMER10"));
    }

    // Каждое изменение видит результат предыдущего: 32 одновременных прибавления дают ровно 32.
    @Test
    void concurrentUpdatesOfOneCodeAreAppliedOneAfterAnother() throws Exception {
        int requests = 32;
        promoCodes.add(promo("10"));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        try {
            List<Future<Optional<PromoCode>>> results = IntStream.range(0, requests)
                    .<Callable<Optional<PromoCode>>>mapToObj(i -> () -> {
                        start.await();
                        return promoCodes.update("SUMMER10", InMemoryPromoCodeRepositoryTest::oneMoreUse);
                    }).map(pool::submit).toList();
            start.countDown();
            for (Future<Optional<PromoCode>> result : results) {
                assertTrue(result.get().isPresent());
            }
            assertEquals(requests, promoCodes.find("SUMMER10").orElseThrow().usedCount());
        } finally {
            pool.shutdownNow();
        }
    }

    private static PromoCode oneMoreUse(PromoCode promo) {
        return new PromoCode(promo.code(), promo.type(), promo.value(), promo.validFrom(), promo.validTo(),
                promo.usageLimit(), promo.usedCount() + 1, promo.minOrderAmount(), promo.active());
    }

    private static PromoCode other() {
        return new PromoCode("WINTER20", PromoType.FIXED, new BigDecimal("20.00"), LocalDate.parse("2027-12-01"),
                LocalDate.parse("2027-12-31"), 5, 0, Money.ZERO, true);
    }

    private static PromoCode promo(String value) {
        return new PromoCode("SUMMER10", PromoType.PERCENT, new BigDecimal(value), LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), 100, 0, Money.ZERO, true);
    }
}
