package com.example.checkout.adapter.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    private static PromoCode promo(String value) {
        return new PromoCode("SUMMER10", PromoType.PERCENT, new BigDecimal(value), LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), 100, 0, Money.ZERO, true);
    }
}
