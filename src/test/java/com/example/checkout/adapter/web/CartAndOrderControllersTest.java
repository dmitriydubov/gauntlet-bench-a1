package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryIdempotencyKeyRepository;
import com.example.checkout.adapter.memory.InMemoryOrderRepository;
import com.example.checkout.adapter.memory.InMemoryProductCatalog;
import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.adapter.web.ApiViews.AddItemRequest;
import com.example.checkout.adapter.web.ApiViews.CartView;
import com.example.checkout.adapter.web.ApiViews.LineView;
import com.example.checkout.adapter.web.ApiViews.OrderView;
import com.example.checkout.adapter.web.ApiViews.PlaceOrderRequest;
import com.example.checkout.application.CartPrices;
import com.example.checkout.application.CartRepository;
import com.example.checkout.application.CartService;
import com.example.checkout.application.CatalogService;
import com.example.checkout.application.CheckoutException;
import com.example.checkout.application.IdempotentOrders;
import com.example.checkout.application.OrderPricing;
import com.example.checkout.application.OrderService;
import com.example.checkout.application.PromoCodeRepository;
import com.example.checkout.application.PromoCodeService;
import com.example.checkout.application.PromoCodeUsage;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.node.JsonNodeFactory;

class CartAndOrderControllersTest {

    private static final String CREATED_AT = "2027-03-01T09:30:00Z";

    private final InMemoryProductCatalog products = new InMemoryProductCatalog();
    private final CartRepository carts = new InMemoryCartRepository();
    private final PromoCodeRepository promoCodes = new InMemoryPromoCodeRepository();
    private final Clock clock = Clock.fixed(Instant.parse(CREATED_AT), ZoneOffset.UTC);
    private final CartPrices prices = new CartPrices(new PromoCodeService(promoCodes), clock);
    private final CartController cartController = new CartController(new CartService(carts, products, () -> "cart-1",
            prices));
    private final AtomicInteger orderIds = new AtomicInteger();
    private final OrderService orders = new OrderService(new OrderPricing(carts, prices, clock),
            new PromoCodeUsage(promoCodes), new InMemoryOrderRepository(), () -> "order-" + orderIds.incrementAndGet());
    private final OrderController orderController = new OrderController(
            new IdempotentOrders(orders, new InMemoryIdempotencyKeyRepository()), orders);

    @Test
    void aCartIsReadWithItsLinesAndSums() {
        new CatalogService(products).create("TEA-1", "Tea", "120.50", false);
        new CatalogService(products).create("CUP-1", "Cup", "300.00", true);
        assertEquals(new CartView("cart-1", List.of(), "0.00", "0.00", Optional.empty(), "0.00", "0.00"),
                cartController.create());
        cartController.addItem("cart-1", new AddItemRequest("TEA-1", 2));
        CartView filled = cartController.addItem("cart-1", new AddItemRequest("CUP-1", 1));
        assertEquals(new CartView("cart-1", List.of(new LineView("TEA-1", "Tea", "120.50", 2, "241.00", false),
                new LineView("CUP-1", "Cup", "300.00", 1, "300.00", true)), "541.00", "241.00", Optional.empty(),
                "0.00", "541.00"), filled);
        assertEquals(filled, cartController.get("cart-1"));
    }

    // Новый заказ — 201, повтор с тем же ключом — 200 тем же заказом; чтение отдаёт его же.
    @Test
    void aNewOrderIsCreatedAndARepeatIsOk() {
        filledCart();
        OrderView order = new OrderView("order-1", "cart-1", List.of(new LineView("TEA-1", "Tea", "120.50", 2,
                "241.00", false)), "241.00", Optional.empty(), "0.00", "241.00", CREATED_AT);
        PlaceOrderRequest keyed = new PlaceOrderRequest("cart-1", JsonNodeFactory.instance.stringNode("order-7f3c"));
        assertEquals(ResponseEntity.status(HttpStatus.CREATED).body(order), orderController.place(keyed));
        assertEquals(ResponseEntity.ok(order), orderController.place(keyed));
        assertEquals(order, orderController.get("order-1"));
    }

    @Test
    void anOrderWithoutAKeyIsAlwaysNew() {
        filledCart();
        PlaceOrderRequest unkeyed = new PlaceOrderRequest("cart-1", null);
        assertEquals(HttpStatus.CREATED, orderController.place(unkeyed).getStatusCode());
        ResponseEntity<OrderView> second = orderController.place(unkeyed);
        assertEquals(HttpStatus.CREATED, second.getStatusCode());
        assertEquals("order-2", second.getBody().id());
    }

    // cartId проверяется первым: раньше ключа и раньше поиска корзины.
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void anOrderWithoutACartIdIsRefusedByTheFieldBeforeTheKeyAndTheCart(String cartId) {
        CheckoutException e = assertThrows(CheckoutException.class,
                () -> orderController.place(new PlaceOrderRequest(cartId, JsonNodeFactory.instance.stringNode(""))));
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("cartId", e.detail());
    }

    @Test
    void aKeyThatIsNotTextIsRefusedBeforeTheCartIsLookedFor() {
        CheckoutException e = assertThrows(CheckoutException.class,
                () -> orderController.place(new PlaceOrderRequest("none", JsonNodeFactory.instance.numberNode(5))));
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("idempotencyKey", e.detail());
    }

    private void filledCart() {
        new CatalogService(products).create("TEA-1", "Tea", "120.50", false);
        cartController.create();
        cartController.addItem("cart-1", new AddItemRequest("TEA-1", 2));
    }
}
