package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryProductCatalog;
import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartLine;
import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.Product;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CartServiceTest {

    private static final PromoCode WELCOME = new PromoCode("WELCOME", PromoType.FIXED, new BigDecimal("500.00"),
            LocalDate.parse("2027-01-01"), LocalDate.parse("2027-12-31"), 100, 0, Money.parse("1000.00"), true);

    private final InMemoryProductCatalog products = new InMemoryProductCatalog();
    private final InMemoryCartRepository carts = new InMemoryCartRepository();
    private final PromoCodeShelf shelf = new PromoCodeShelf();
    private final AtomicInteger counter = new AtomicInteger();
    private final CartService service = new CartService(carts, products, () -> "cart-" + counter.incrementAndGet(),
            prices());

    @Test
    void aNewCartIsEmptyAndKept() {
        PricedCart cart = service.create();
        assertEquals(new PricedCart(new CartSnapshot("cart-1", List.of(), Money.ZERO, Money.ZERO, Optional.empty()),
                Optional.empty(), Money.ZERO, Money.ZERO), cart);
        assertTrue(carts.find("cart-1").orElseThrow().snapshot().lines().isEmpty());
        assertEquals(cart, service.get("cart-1"));
    }

    @Test
    void productsAreAddedToTheCart() {
        new CatalogService(products).create("TEA-1", "Tea", "120.50", false);
        String cartId = service.create().cart().id();
        service.addItem(cartId, "TEA-1", 2);
        PricedCart again = service.addItem(cartId, "TEA-1", 1);
        assertEquals(3, again.cart().lines().get(0).quantity());
        assertEquals(Money.parse("361.50"), again.total());
        assertEquals(Money.parse("361.50"), service.get(cartId).cart().subtotal());
    }

    @Test
    void theCartIsSavedWithTheAddedProduct() {
        CartService copying = new CartService(new CopyingCartRepository(), products, () -> "cart-1", prices());
        Product tea = new CatalogService(products).create("TEA-1", "Tea", "120.50", false);
        copying.create();
        copying.addItem("cart-1", "TEA-1", 2);
        assertEquals(List.of(new CartLine(tea, 2)), copying.get("cart-1").cart().lines());
    }

    // Каждый ответ корзины пересчитывает скидку закреплённого промокода по текущему составу.
    @Test
    void everyReplyPricesThePinnedCode() {
        shelf.put(WELCOME);
        new CatalogService(products).create("TEA-1000", "Tea", "1000.00", false);
        new CatalogService(products).create("MUG-500", "Mug", "500.00", true);
        String cartId = service.create().cart().id();
        service.addItem(cartId, "TEA-1000", 1);
        carts.find(cartId).orElseThrow().pinPromoCode(WELCOME, LocalDate.parse("2027-07-15"));
        assertEquals(Money.parse("300.00"), service.get(cartId).discount());
        PricedCart withMug = service.addItem(cartId, "MUG-500", 1);
        assertEquals(Optional.of(new PromoCheck("WELCOME", Optional.empty())), withMug.promo());
        assertEquals(Money.parse("450.00"), withMug.discount());
        assertEquals(Money.parse("1050.00"), withMug.total());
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
        String cartId = service.create().cart().id();
        CheckoutException e = assertThrows(CheckoutException.class, () -> service.addItem(cartId, "NONE", 1));
        assertEquals("product NONE", e.detail());
        assertTrue(service.get(cartId).cart().lines().isEmpty());
    }

    private CartPrices prices() {
        return new CartPrices(new PromoCodeService(shelf),
                Clock.fixed(Instant.parse("2027-07-15T09:00:00Z"), ZoneOffset.UTC));
    }

    /**
     * Хранит копию каждой сохранённой корзины, как база данных: изменение корзины попадает в хранилище только через
     * {@code save}.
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
