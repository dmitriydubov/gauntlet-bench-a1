package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryOrderRepository;
import com.example.checkout.adapter.memory.InMemoryProductCatalog;
import com.example.checkout.adapter.web.ApiViews.AddItemRequest;
import com.example.checkout.adapter.web.ApiViews.CartView;
import com.example.checkout.adapter.web.ApiViews.LineView;
import com.example.checkout.adapter.web.ApiViews.PlaceOrderRequest;
import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.application.CartPrices;
import com.example.checkout.application.CartRepository;
import com.example.checkout.application.CartService;
import com.example.checkout.application.CatalogService;
import com.example.checkout.application.CheckoutException;
import com.example.checkout.application.OrderService;
import com.example.checkout.application.PromoCodeService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CartAndOrderControllersTest {

    private final InMemoryProductCatalog products = new InMemoryProductCatalog();
    private final CartRepository carts = new InMemoryCartRepository();
    private final Clock clock = Clock.fixed(Instant.parse("2027-03-01T09:30:00Z"), ZoneOffset.UTC);
    private final CartController cartController = new CartController(new CartService(carts, products, () -> "cart-1",
            new CartPrices(new PromoCodeService(new InMemoryPromoCodeRepository()), clock)));
    private final OrderController orderController = new OrderController(new OrderService(carts,
            new InMemoryOrderRepository(), () -> "order-1", clock));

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

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void anOrderWithoutACartIdIsRefusedByTheFieldBeforeTheCartIsLookedFor(String cartId) {
        CheckoutException e = assertThrows(CheckoutException.class,
                () -> orderController.place(new PlaceOrderRequest(cartId)));
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("cartId", e.detail());
    }
}
