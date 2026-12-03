package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryOrderRepository;
import com.example.checkout.adapter.memory.InMemoryProductCatalog;
import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.Order;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class OrderServiceTest {

    private static final Instant NOW = Instant.parse("2027-03-01T09:30:00Z");

    private final InMemoryProductCatalog products = new InMemoryProductCatalog();
    private final InMemoryCartRepository carts = new InMemoryCartRepository();
    private final AtomicInteger counter = new AtomicInteger();
    private final IdGenerator ids = () -> "id-" + counter.incrementAndGet();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final CartService cartService = new CartService(carts, products, ids,
            new CartPrices(new PromoCodeService(new InMemoryPromoCodeRepository()), clock));
    private final OrderService orders = new OrderService(carts, new InMemoryOrderRepository(), ids, clock);

    @Test
    void anOrderTakesWhatTheCartHolds() {
        new CatalogService(products).create("TEA-1", "Tea", "120.50", false);
        String cartId = cartService.create().cart().id();
        cartService.addItem(cartId, "TEA-1", 2);

        Order order = orders.place(cartId);

        assertEquals(cartId, order.cartId());
        assertEquals(cartService.get(cartId).cart().lines(), order.lines());
        assertEquals(Money.parse("241.00"), order.subtotal());
        assertEquals(Money.parse("241.00"), order.total());
        assertEquals(NOW, order.createdAt());
        assertEquals(order, orders.get(order.id()));
    }

    @Test
    void theSameCartCanBeOrderedAgain() {
        new CatalogService(products).create("TEA-1", "Tea", "1", false);
        String cartId = cartService.create().cart().id();
        cartService.addItem(cartId, "TEA-1", 1);
        assertNotEquals(orders.place(cartId).id(), orders.place(cartId).id());
    }

    @Test
    void anEmptyCartCannotBeOrdered() {
        String cartId = cartService.create().cart().id();
        CheckoutException e = assertThrows(CheckoutException.class, () -> orders.place(cartId));
        assertEquals(CheckoutException.Kind.UNPROCESSABLE, e.kind());
        assertEquals("EMPTY_CART", e.code());
    }

    @Test
    void unknownCartsAndOrdersAreNotFound() {
        assertEquals("cart none", assertThrows(CheckoutException.class, () -> orders.place("none")).detail());
        assertEquals("order none", assertThrows(CheckoutException.class, () -> orders.get("none")).detail());
    }
}
