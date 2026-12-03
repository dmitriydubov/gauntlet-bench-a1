package com.example.checkout.application;

import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.Product;

/**
 * Корзины: создание, добавление товара, чтение. Каждый ответ — корзина с ценой по снимку, взятому вместе с
 * изменением.
 */
public final class CartService {

    private final CartRepository carts;
    private final ProductCatalog catalog;
    private final IdGenerator ids;
    private final CartPrices prices;

    public CartService(CartRepository carts, ProductCatalog catalog, IdGenerator ids, CartPrices prices) {
        this.carts = carts;
        this.catalog = catalog;
        this.ids = ids;
        this.prices = prices;
    }

    public PricedCart create() {
        Cart cart = new Cart(ids.next());
        carts.save(cart);
        return prices.price(cart.snapshot());
    }

    public PricedCart addItem(String cartId, String sku, int quantity) {
        Cart cart = find(cartId);
        Product product = catalog.find(sku).orElseThrow(() -> CheckoutException.notFound("product", sku));
        CartSnapshot added = cart.add(product, quantity);
        carts.save(cart);
        return prices.price(added);
    }

    public PricedCart get(String cartId) {
        return prices.price(find(cartId).snapshot());
    }

    private Cart find(String cartId) {
        return carts.find(cartId).orElseThrow(() -> CheckoutException.notFound("cart", cartId));
    }
}
