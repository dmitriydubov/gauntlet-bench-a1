package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryIdempotencyKeyRepository;
import com.example.checkout.domain.Cart;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.Order;
import com.example.checkout.domain.Product;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class IdempotentOrdersTest {

    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final String KEY = "order-7f3c";
    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);

    private final GatedCartRepository carts = new GatedCartRepository();
    private final PromoCodeShelf shelf = new PromoCodeShelf();
    private final RecordingOrderRepository saved = new RecordingOrderRepository();
    private final AtomicReference<Throwable> saveFailure = new AtomicReference<>();
    private final WatchedKeys keys = new WatchedKeys();
    private final AtomicInteger counter = new AtomicInteger();
    private final IdempotentOrders orders = new IdempotentOrders(orderService(), keys);
    private final ExecutorService pool = Executors.newCachedThreadPool();

    @AfterEach
    void stopThreads() {
        carts.open();
        pool.shutdownNow();
    }

    @Test
    void withoutAKeyEveryRequestPlacesANewOrder() {
        cart("a", true);
        PlacedOrder first = orders.place("a", RequestField.absent());
        PlacedOrder second = orders.place("a", RequestField.absent());
        assertEquals(Placement.CREATED, first.placement());
        assertEquals(Placement.CREATED, second.placement());
        assertNotEquals(first.order().id(), second.order().id());
        assertEquals(2, used());
    }

    @Test
    void theSameKeyAndCartGiveTheSameOrderAndCountTheUseOnce() {
        cart("a", true);
        PlacedOrder first = orders.place("a", RequestField.of(KEY));
        PlacedOrder again = orders.place("a", RequestField.of(KEY));
        assertEquals(new PlacedOrder(first.order(), Placement.CREATED), first);
        assertEquals(new PlacedOrder(first.order(), Placement.REPEATED), again);
        assertEquals(List.of(first.order()), saved.saved());
        assertEquals(1, used());
    }

    // Ключ сравнивается как прислан: регистр и пробелы по краям делают его другим ключом.
    @Test
    void keysThatDifferInCaseOrSpacesAreDifferentKeys() {
        cart("a", true);
        Order first = orders.place("a", RequestField.of(KEY)).order();
        assertEquals(Placement.CREATED, orders.place("a", RequestField.of(" " + KEY + " ")).placement());
        assertEquals(Placement.CREATED, orders.place("a", RequestField.of(KEY.toUpperCase())).placement());
        assertEquals(first, orders.place("a", RequestField.of(KEY)).order());
    }

    // Занятый ключ проверяется раньше корзины: несуществующая и пустая корзина — тоже другая корзина.
    @Test
    void theSameKeyWithAnotherCartIsAConflictNamingTheKey() {
        cart("a", true);
        cart("b", true);
        carts.save(new Cart("empty"));
        Order first = orders.place("a", RequestField.of(KEY)).order();
        for (String other : List.of("b", "none", "empty")) {
            CheckoutException e = assertThrows(CheckoutException.class,
                    () -> orders.place(other, RequestField.of(KEY)));
            assertEquals(CheckoutException.Kind.CONFLICT, e.kind());
            assertEquals("IDEMPOTENCY_CONFLICT", e.code());
            assertEquals(KEY, e.detail());
        }
        assertEquals(new PlacedOrder(first, Placement.REPEATED), orders.place("a", RequestField.of(KEY)));
        assertEquals(1, saved.saved().size());
        assertEquals(1, used());
    }

    @Test
    void anInvalidKeyIsRefusedBeforeTheKeyIsLookedUpAndTheCartIsFound() {
        cart("a", true);
        orders.place("a", RequestField.of(KEY));
        assertInvalidKey(() -> orders.place("none", RequestField.of("")));
        assertInvalidKey(() -> orders.place("b", RequestField.malformed()));
        assertInvalidKey(() -> orders.place("a", RequestField.of("a".repeat(65))));
        assertEquals(1, saved.saved().size());
    }

    // Отказ не занимает ключ: следующий запрос с тем же ключом оформляется заново.
    @Test
    void aRefusalLeavesTheKeyFree() {
        Cart cart = new Cart("a");
        carts.save(cart);
        assertEquals("cart none", assertThrows(CheckoutException.class,
                () -> orders.place("none", RequestField.of(KEY))).detail());
        assertEquals("EMPTY_CART", assertThrows(CheckoutException.class,
                () -> orders.place("a", RequestField.of(KEY))).code());
        cart.add(TEA, 1);
        assertEquals(Placement.CREATED, orders.place("a", RequestField.of(KEY)).placement());
        assertEquals(Placement.REPEATED, orders.place("a", RequestField.of(KEY)).placement());
    }

    // Ключ освобождается раньше, чем ожидающие узнают об отказе: запрос, пришедший после этого, не получает чужой
    // отказ, а оформляется заново.
    @Test
    void theKeyIsReleasedBeforeTheOutcomeOfARefusalIsKnown() {
        carts.save(new Cart("a"));
        assertThrows(CheckoutException.class, () -> orders.place("a", RequestField.of(KEY)));
        assertEquals(List.of(false), keys.doneWhenReleased());
    }

    // Ошибка программы тоже освобождает ключ, и раньше, чем ожидающие узнают исход; сама ошибка выходит как есть.
    @Test
    void theKeyIsReleasedBeforeTheOutcomeOfAFailureOfTheProgramIsKnown() {
        cart("a", true);
        IllegalStateException broken = new IllegalStateException("the store is down");
        saveFailure.set(broken);
        assertSame(broken, assertThrows(IllegalStateException.class, () -> orders.place("a", RequestField.of(KEY))));
        assertEquals(List.of(false), keys.doneWhenReleased());
    }

    @Test
    void aRequestWithTheSameKeyWaitsForTheFirstAndGetsItsOrder() throws Exception {
        cart("a", true);
        carts.close();
        Future<PlacedOrder> first = pool.submit(() -> orders.place("a", RequestField.of(KEY)));
        carts.awaitEntered();
        Future<PlacedOrder> second = pool.submit(() -> orders.place("a", RequestField.of(KEY)));
        assertThrows(TimeoutException.class, () -> second.get(200, TimeUnit.MILLISECONDS));
        carts.open();
        Order order = first.get(PATIENCE.toSeconds(), TimeUnit.SECONDS).order();
        assertEquals(new PlacedOrder(order, Placement.REPEATED), second.get(PATIENCE.toSeconds(), TimeUnit.SECONDS));
        assertEquals(1, carts.finds());
        assertEquals(1, used());
    }

    // Пока первый запрос оформляется, запрос с тем же ключом и другой корзиной получает 409 сразу, не дожидаясь.
    @Test
    void anotherCartIsAConflictAtOnceWhileTheFirstIsStillBeingPlaced() throws Exception {
        cart("a", true);
        carts.close();
        Future<PlacedOrder> first = pool.submit(() -> orders.place("a", RequestField.of(KEY)));
        carts.awaitEntered();
        CheckoutException e = assertTimeoutPreemptively(PATIENCE,
                () -> assertThrows(CheckoutException.class, () -> orders.place("b", RequestField.of(KEY))));
        assertEquals("IDEMPOTENCY_CONFLICT", e.code());
        assertFalse(first.isDone());
        carts.open();
        assertEquals(Placement.CREATED, first.get(PATIENCE.toSeconds(), TimeUnit.SECONDS).placement());
    }

    @Test
    void waitingRequestsGetTheRefusalOfTheFirstAndTheKeyIsFreeAfterwards() throws Exception {
        Cart cart = new Cart("a");
        carts.save(cart);
        carts.close();
        Future<PlacedOrder> first = pool.submit(() -> orders.place("a", RequestField.of(KEY)));
        carts.awaitEntered();
        Future<PlacedOrder> second = pool.submit(() -> orders.place("a", RequestField.of(KEY)));
        assertThrows(TimeoutException.class, () -> second.get(200, TimeUnit.MILLISECONDS));
        carts.open();
        CheckoutException refusal = failure(first, CheckoutException.class);
        assertEquals("EMPTY_CART", refusal.code());
        assertSame(refusal, failure(second, CheckoutException.class));
        cart.add(TEA, 1);
        assertEquals(Placement.CREATED, orders.place("a", RequestField.of(KEY)).placement());
    }

    // Ошибка программы у первого запроса: ключ освобождается, ожидающие не висят, а получают ошибку.
    @Test
    void aFailureOfTheProgramReleasesTheKeyAndWakesTheWaiting() throws Exception {
        assertFailureReleasesTheKey(new IllegalStateException("the store is down"));
    }

    @Test
    void anErrorReleasesTheKeyAndWakesTheWaitingToo() throws Exception {
        assertFailureReleasesTheKey(new AssertionError("simulated error"));
    }

    @Test
    void concurrentRequestsWithOneKeyAndCartPlaceOneOrder() throws Exception {
        cart("a", true);
        List<PlacedOrder> placed = new CopyOnWriteArrayList<>();
        for (Future<PlacedOrder> result : atOnce(16, i -> "a")) {
            placed.add(result.get(PATIENCE.toSeconds(), TimeUnit.SECONDS));
        }
        Order order = saved.saved().get(0);
        assertEquals(1, saved.saved().size());
        assertEquals(1, placed.stream().filter(one -> one.placement() == Placement.CREATED).count());
        assertTrue(placed.stream().allMatch(one -> one.order().equals(order)));
        assertEquals(1, used());
    }

    // Один ключ, две корзины одновременно: заказ один; запросы его корзины получают его, другой корзины — 409.
    @Test
    void concurrentRequestsWithOneKeyAndTwoCartsPlaceOneOrder() throws Exception {
        cart("a", true);
        cart("b", true);
        List<Future<PlacedOrder>> results = atOnce(16, i -> i % 2 == 0 ? "a" : "b");
        assertEquals(1, saved.saved().size());
        Order order = saved.saved().get(0);
        int created = 0;
        for (int i = 0; i < results.size(); i++) {
            String cartId = i % 2 == 0 ? "a" : "b";
            created += outcome(results.get(i), cartId, order);
        }
        assertEquals(1, created);
        assertEquals(1, used());
    }

    private int outcome(Future<PlacedOrder> result, String cartId, Order order) throws Exception {
        if (!cartId.equals(order.cartId())) {
            assertEquals("IDEMPOTENCY_CONFLICT", failure(result, CheckoutException.class).code());
            return 0;
        }
        PlacedOrder placed = result.get(PATIENCE.toSeconds(), TimeUnit.SECONDS);
        assertEquals(order, placed.order());
        return placed.placement() == Placement.CREATED ? 1 : 0;
    }

    private void assertFailureReleasesTheKey(Throwable broken) throws Exception {
        cart("a", true);
        saveFailure.set(broken);
        carts.close();
        Future<PlacedOrder> first = pool.submit(() -> orders.place("a", RequestField.of(KEY)));
        carts.awaitEntered();
        Future<PlacedOrder> second = pool.submit(() -> orders.place("a", RequestField.of(KEY)));
        assertThrows(TimeoutException.class, () -> second.get(200, TimeUnit.MILLISECONDS));
        carts.open();
        assertSame(broken, failure(first, Throwable.class));
        assertInstanceOf(CompletionException.class, failure(second, Throwable.class));
        saveFailure.set(null);
        assertEquals(Placement.CREATED, orders.place("a", RequestField.of(KEY)).placement());
    }

    private List<Future<PlacedOrder>> atOnce(int requests, IntFunction<String> cartOf)
            throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<PlacedOrder>> results = IntStream.range(0, requests)
                .<Callable<PlacedOrder>>mapToObj(i -> () -> {
                    start.await();
                    return orders.place(cartOf.apply(i), RequestField.of(KEY));
                }).map(pool::submit).toList();
        start.countDown();
        for (Future<PlacedOrder> result : results) {
            awaitDone(result);
        }
        return results;
    }

    private static void awaitDone(Future<PlacedOrder> result) throws InterruptedException {
        try {
            result.get(PATIENCE.toSeconds(), TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException e) {
            assertTrue(result.isDone(), e.toString());
        }
    }

    private static <T extends Throwable> T failure(Future<PlacedOrder> result, Class<T> kind) throws Exception {
        ExecutionException e = assertThrows(ExecutionException.class,
                () -> result.get(PATIENCE.toSeconds(), TimeUnit.SECONDS));
        return assertInstanceOf(kind, e.getCause());
    }

    private static void assertInvalidKey(Runnable order) {
        CheckoutException e = assertThrows(CheckoutException.class, order::run);
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("idempotencyKey", e.detail());
    }

    private OrderService orderService() {
        Clock clock = Clock.fixed(Instant.parse("2027-07-15T09:00:00Z"), ZoneOffset.UTC);
        OrderRepository failing = new OrderRepository() {
            @Override
            public void save(Order order) {
                Throwable failure = saveFailure.get();
                if (failure instanceof RuntimeException exception) {
                    throw exception;
                }
                if (failure instanceof Error error) {
                    throw error;
                }
                saved.save(order);
            }

            @Override
            public Optional<Order> find(String id) {
                return saved.find(id);
            }
        };
        return new OrderService(new OrderPricing(carts, new CartPrices(new PromoCodeService(shelf), clock), clock),
                new PromoCodeUsage(shelf), failing, () -> "id-" + counter.incrementAndGet());
    }

    private void cart(String id, boolean pinned) {
        shelf.put(new PromoCode("SUMMER10", PromoType.PERCENT, BigDecimal.TEN, LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), 100, used(), Money.ZERO, true));
        Cart cart = new Cart(id);
        cart.add(TEA, 1);
        if (pinned) {
            cart.pinPromoCode(shelf.find("SUMMER10").orElseThrow(), LocalDate.parse("2027-07-15"));
        }
        carts.save(cart);
    }

    private int used() {
        return shelf.find("SUMMER10").map(PromoCode::usedCount).orElse(0);
    }

    /**
     * Корзины, поиск которых можно задержать: пока ворота закрыты, поиск ждёт, и тест видит, что оформление
     * началось и ещё не закончено.
     */
    private static final class GatedCartRepository implements CartRepository {

        private final CartRepository carts = new InMemoryCartRepository();
        private final AtomicReference<CountDownLatch> gate = new AtomicReference<>(new CountDownLatch(0));
        private final CountDownLatch entered = new CountDownLatch(1);
        private final AtomicInteger finds = new AtomicInteger();

        void close() {
            gate.set(new CountDownLatch(1));
        }

        void open() {
            gate.get().countDown();
        }

        void awaitEntered() throws InterruptedException {
            assertTrue(entered.await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
        }

        int finds() {
            return finds.get();
        }

        @Override
        public void save(Cart cart) {
            carts.save(cart);
        }

        @Override
        public Optional<Cart> find(String id) {
            finds.incrementAndGet();
            entered.countDown();
            try {
                assertTrue(gate.get().await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
            return carts.find(id);
        }
    }

    /**
     * Ключи повтора, которые запоминают, был ли исход оформления уже известен в момент освобождения ключа.
     */
    private static final class WatchedKeys implements IdempotencyKeyRepository {

        private final IdempotencyKeyRepository keys = new InMemoryIdempotencyKeyRepository();
        private final List<Boolean> doneWhenReleased = new CopyOnWriteArrayList<>();

        List<Boolean> doneWhenReleased() {
            return List.copyOf(doneWhenReleased);
        }

        @Override
        public Optional<OrderReservation> reserve(String key, OrderReservation reservation) {
            return keys.reserve(key, reservation);
        }

        @Override
        public void release(String key, OrderReservation reservation) {
            doneWhenReleased.add(reservation.order().isDone());
            keys.release(key, reservation);
        }
    }
}
