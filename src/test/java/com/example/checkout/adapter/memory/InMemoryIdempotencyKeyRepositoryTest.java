package com.example.checkout.adapter.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.checkout.application.OrderReservation;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class InMemoryIdempotencyKeyRepositoryTest {

    private final InMemoryIdempotencyKeyRepository keys = new InMemoryIdempotencyKeyRepository();

    @Test
    void aFreeKeyIsReservedAndAReservedOneNamesItsReservation() {
        OrderReservation first = reservation("A");
        assertEquals(Optional.empty(), keys.reserve("order-7f3c", first));
        assertEquals(Optional.of(first), keys.reserve("order-7f3c", reservation("B")));
        assertEquals(Optional.empty(), keys.reserve("ORDER-7F3C", reservation("B")));
    }

    @Test
    void aReleasedKeyIsFreeAgain() {
        OrderReservation first = reservation("A");
        keys.reserve("order-7f3c", first);
        keys.release("order-7f3c", first);
        assertEquals(Optional.empty(), keys.reserve("order-7f3c", reservation("B")));
    }

    // Освобождает ключ только его оформление: другое оформление той же корзины ключ не снимает.
    @Test
    void aKeyIsReleasedOnlyByItsOwnReservation() {
        OrderReservation first = reservation("A");
        keys.reserve("order-7f3c", first);
        keys.release("order-7f3c", reservation("A"));
        assertEquals(Optional.of(first), keys.reserve("order-7f3c", reservation("A")));
    }

    @Test
    void ofManyReservationsOfOneKeyAtOnceExactlyOneTakesIt() throws Exception {
        int requests = 32;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        try {
            List<Future<Optional<OrderReservation>>> results = IntStream.range(0, requests)
                    .<Callable<Optional<OrderReservation>>>mapToObj(i -> () -> {
                        start.await();
                        return keys.reserve("order-7f3c", reservation("cart-" + i));
                    }).map(pool::submit).toList();
            start.countDown();
            long reserved = 0;
            for (Future<Optional<OrderReservation>> result : results) {
                reserved += result.get().isEmpty() ? 1 : 0;
            }
            assertEquals(1, reserved);
        } finally {
            pool.shutdownNow();
        }
    }

    private static OrderReservation reservation(String cartId) {
        return new OrderReservation(cartId, new CompletableFuture<>());
    }
}
