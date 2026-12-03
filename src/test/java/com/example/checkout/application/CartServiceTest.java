package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryProductCatalog;
import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartLine;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.Product;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CartServiceTest {

    private final InMemoryProductCatalog products = new InMemoryProductCatalog();
    private final InMemoryCartRepository carts = new InMemoryCartRepository();
    private final AtomicInteger counter = new AtomicInteger();
    private final CartService service = new CartService(carts, products, () -> "cart-" + counter.incrementAndGet());

    @Test
    void aNewCartIsEmptyAndKept() {
        Cart cart = service.create();
        assertEquals("cart-1", cart.id());
        assertTrue(cart.isEmpty());
        assertSame(cart, service.get("cart-1"));
    }

    @Test
    void productsAreAddedToTheCart() {
        new CatalogService(products).create("TEA-1", "Tea", "120.50", false);
        Cart cart = service.create();
        service.addItem(cart.id(), "TEA-1", 2);
        Cart again = service.addItem(cart.id(), "TEA-1", 1);
        assertEquals(3, again.lines().get(0).quantity());
        assertEquals(Money.parse("361.50"), service.get(cart.id()).subtotal());
    }

    @Test
    void theCartIsSavedWithTheAddedProduct() {
        CartService copying = new CartService(new CopyingCartRepository(), products, () -> "cart-1");
        Product tea = new CatalogService(products).create("TEA-1", "Tea", "120.50", false);
        copying.create();
        copying.addItem("cart-1", "TEA-1", 2);
        assertEquals(List.of(new CartLine(tea, 2)), copying.get("cart-1").lines());
    }

    @Test
    void anUnknownCartIsNotFound() {
        CheckoutException e = assertThrows(CheckoutException.class, () -> service.get("none"));
        assertEquals(CheckoutException.Kind.NOT_FOUND, e.kind());
        assertEquals("cart none", e.detail());
        assertThrows(CheckoutException.class, () -> service.addItem("none", "TEA-1", 1));
    }

    @Test
    void anUnknownProductIsNotFound() {
        Cart cart = service.create();
        CheckoutException e = assertThrows(CheckoutException.class, () -> service.addItem(cart.id(), "NONE", 1));
        assertEquals("product NONE", e.detail());
        assertTrue(service.get(cart.id()).isEmpty());
    }

    /**
     * Keeps a copy of every saved cart, as a database would: a change to a cart reaches the store only through save.
     */
    private static final class CopyingCartRepository implements CartRepository {

        private final Map<String, Cart> saved = new HashMap<>();

        @Override
        public void save(Cart cart) {
            saved.put(cart.id(), copy(cart));
        }

        @Override
        public Optional<Cart> find(String id) {
            return Optional.ofNullable(saved.get(id)).map(CopyingCartRepository::copy);
        }

        private static Cart copy(Cart cart) {
            Cart copy = new Cart(cart.id());
            cart.lines().forEach(line -> copy.add(line.product(), line.quantity()));
            return copy;
        }
    }
}
