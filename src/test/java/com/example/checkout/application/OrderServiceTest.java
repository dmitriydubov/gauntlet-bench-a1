package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.Order;
import com.example.checkout.domain.Product;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoReason;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class OrderServiceTest {

    private static final Instant NOW = Instant.parse("2027-07-15T09:30:00Z");
    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);
    private static final Product MUG = new Product("MUG-500", "Mug", Money.parse("500.00"), true);
    private static final Product CANDY = new Product("CANDY-001", "Candy", Money.parse("0.01"), false);

    private final CartRepository carts = new InMemoryCartRepository();
    private final PromoCodeShelf shelf = new PromoCodeShelf();
    private final RecordingOrderRepository saved = new RecordingOrderRepository();
    private final AtomicInteger counter = new AtomicInteger();
    private final IdGenerator ids = () -> "id-" + counter.incrementAndGet();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final OrderService orders = service(saved);

    @Test
    void anOrderTakesWhatTheCartHoldsWithTheDiscountOfItsPromoCode() {
        shelf.put(promo("SUMMER10", PromoType.PERCENT, "10", 100));
        Cart cart = cart("c1", "SUMMER10", TEA, MUG);
        CartSnapshot before = cart.snapshot();

        Order order = orders.place("c1");

        assertEquals(new Order("id-1", "c1", before.lines(), Money.parse("1500.00"), Optional.of("SUMMER10"),
                Money.parse("100.00"), Money.parse("1400.00"), NOW), order);
        assertEquals(order, orders.get("id-1"));
        assertEquals(List.of(order), saved.saved());
        assertEquals(1, used("SUMMER10"));
        assertEquals(before, cart.snapshot());
    }

    @Test
    void anOrderWithoutAPromoCodeHasNoDiscountAndCountsNothing() {
        shelf.put(promo("SUMMER10", PromoType.PERCENT, "10", 100));
        cart("c1", "", TEA, MUG);
        Order order = orders.place("c1");
        assertEquals(Optional.empty(), order.promoCode());
        assertEquals(Money.ZERO, order.discount());
        assertEquals(Money.parse("1500.00"), order.total());
        assertEquals(0, used("SUMMER10"));
    }

    // Применимый промокод со скидкой 0.00 попадает в заказ и засчитывается: потолок 30 % от 0.01 — 0.00.
    @Test
    void anApplicablePromoCodeWithAZeroDiscountIsInTheOrderAndCounted() {
        shelf.put(promo("FIX500", PromoType.FIXED, "500.00", 100));
        cart("c1", "FIX500", CANDY);
        Order order = orders.place("c1");
        assertEquals(Optional.of("FIX500"), order.promoCode());
        assertEquals(Money.ZERO, order.discount());
        assertEquals(Money.parse("0.01"), order.total());
        assertEquals(1, used("FIX500"));
    }

    @Test
    void theSameCartCanBeOrderedAgainAndEveryOrderCounts() {
        shelf.put(promo("SUMMER10", PromoType.PERCENT, "10", 100));
        cart("c1", "SUMMER10", TEA);
        assertNotEquals(orders.place("c1").id(), orders.place("c1").id());
        assertEquals(2, used("SUMMER10"));
    }

    @Test
    void theLastUseGoesToOneOrderAndTheNextIsRefused() {
        shelf.put(promo("SUMMER10", PromoType.PERCENT, "10", 1));
        cart("a", "SUMMER10", TEA);
        cart("b", "SUMMER10", TEA);
        orders.place("a");
        CheckoutException e = assertThrows(CheckoutException.class, () -> orders.place("b"));
        assertEquals("PROMO_NOT_APPLICABLE", e.code());
        assertEquals(PromoReason.USAGE_LIMIT_REACHED.name(), e.detail());
        assertEquals(1, saved.saved().size());
        assertEquals(1, used("SUMMER10"));
    }

    // Ни один отказ не засчитывает использование и не сохраняет заказ.
    @Test
    void aRefusedOrderCountsNothingAndSavesNothing() {
        shelf.put(promo("SUMMER10", PromoType.PERCENT, "10", 100));
        carts.save(new Cart("empty"));
        cart("c1", "SUMMER10", TEA);
        assertEquals("cart none", assertThrows(CheckoutException.class, () -> orders.place("none")).detail());
        assertEquals("EMPTY_CART", assertThrows(CheckoutException.class, () -> orders.place("empty")).code());
        OrderService late = new OrderService(new OrderPricing(carts, new CartPrices(new PromoCodeService(shelf),
                Clock.fixed(Instant.parse("2027-08-31T21:00:00Z"), ZoneOffset.UTC)),
                Clock.fixed(Instant.parse("2027-08-31T21:00:00Z"), ZoneOffset.UTC)), new PromoCodeUsage(shelf),
                saved, ids);
        assertEquals(PromoReason.EXPIRED.name(), assertThrows(CheckoutException.class, () -> late.place("c1")).detail());
        assertEquals(List.of(), saved.saved());
        assertEquals(0, used("SUMMER10"));
    }

    // Строгий лимит при одновременных заказах: заказов с промокодом ровно usageLimit, остальным — отказ.
    @Test
    void concurrentOrdersOfManyCartsGetNoMoreUsesThanTheLimit() throws Exception {
        int cartCount = 32;
        shelf.put(promo("SUMMER10", PromoType.PERCENT, "10", 5));
        IntStream.range(0, cartCount).forEach(i -> cart("c" + i, "SUMMER10", TEA));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(cartCount);
        try {
            List<Future<Order>> results = IntStream.range(0, cartCount).<Callable<Order>>mapToObj(i -> () -> {
                start.await();
                return orders.place("c" + i);
            }).map(pool::submit).toList();
            start.countDown();
            int refused = 0;
            for (Future<Order> result : results) {
                refused += refused(result);
            }
            assertEquals(cartCount - 5, refused);
            assertEquals(5, saved.saved().size());
            assertEquals(5, used("SUMMER10"));
        } finally {
            pool.shutdownNow();
        }
    }

    // Использование засчитывается до сохранения: если сохранение упало, засчитанное использование остаётся без
    // заказа. Это принятый риск ошибки программы; отказы правил идут раньше засчёта.
    @Test
    void aFailureToSaveTheOrderLeavesTheUseCounted() {
        shelf.put(promo("SUMMER10", PromoType.PERCENT, "10", 100));
        cart("c1", "SUMMER10", TEA);
        IllegalStateException broken = new IllegalStateException("the store is down");
        OrderRepository failing = new OrderRepository() {
            @Override
            public void save(Order order) {
                throw broken;
            }

            @Override
            public Optional<Order> find(String id) {
                return Optional.empty();
            }
        };
        assertSame(broken, assertThrows(IllegalStateException.class, () -> service(failing).place("c1")));
        assertEquals(1, used("SUMMER10"));
    }

    @Test
    void anUnknownOrderIsNotFound() {
        CheckoutException e = assertThrows(CheckoutException.class, () -> orders.get("none"));
        assertEquals(CheckoutException.Kind.NOT_FOUND, e.kind());
        assertEquals("order none", e.detail());
    }

    private static int refused(Future<Order> result) throws InterruptedException {
        try {
            result.get();
            return 0;
        } catch (ExecutionException e) {
            assertEquals(PromoReason.USAGE_LIMIT_REACHED.name(), ((CheckoutException) e.getCause()).detail());
            return 1;
        }
    }

    private OrderService service(OrderRepository orderRepository) {
        CartPrices prices = new CartPrices(new PromoCodeService(shelf), clock);
        return new OrderService(new OrderPricing(carts, prices, clock), new PromoCodeUsage(shelf), orderRepository,
                ids);
    }

    private Cart cart(String id, String code, Product... products) {
        Cart cart = new Cart(id);
        for (Product product : products) {
            cart.add(product, 1);
        }
        shelf.find(code).ifPresent(promo -> cart.pinPromoCode(promo, LocalDate.parse("2027-07-15")));
        carts.save(cart);
        return cart;
    }

    private int used(String code) {
        return shelf.find(code).orElseThrow().usedCount();
    }

    private static PromoCode promo(String code, PromoType type, String value, int limit) {
        return new PromoCode(code, type, new BigDecimal(value), LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), limit, 0, Money.ZERO, true);
    }
}
