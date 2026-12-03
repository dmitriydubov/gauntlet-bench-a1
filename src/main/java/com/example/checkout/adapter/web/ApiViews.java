package com.example.checkout.adapter.web;

import com.example.checkout.adapter.web.PromoViews.PromoCheckView;
import com.example.checkout.domain.CartLine;
import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.Order;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.Product;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;
import java.util.Optional;

/**
 * JSON-формы API. Суммы — строки с двумя знаками после точки, моменты времени — ISO-8601 в UTC.
 */
final class ApiViews {

    private ApiViews() {
    }

    record ProductRequest(String sku, String name, String price, Boolean promotional) {
    }

    record ProductView(String sku, String name, String price, boolean promotional) {

        static ProductView of(Product product) {
            return new ProductView(product.sku(), product.name(), product.price().toString(), product.promotional());
        }
    }

    record AddItemRequest(String sku, Integer quantity) {
    }

    record LineView(String sku, String name, String price, int quantity, String total, boolean promotional) {

        static LineView of(CartLine line) {
            Product product = line.product();
            return new LineView(product.sku(), product.name(), product.price().toString(), line.quantity(),
                    line.total().toString(), product.promotional());
        }

        static List<LineView> of(List<CartLine> lines) {
            return lines.stream().map(LineView::of).toList();
        }
    }

    /**
     * Корзина с ценой. {@code promo} — закреплённый промокод с его применимостью, {@code null} в JSON, если промокод
     * не закреплён. Порядок ключей — часть API и задан явно, а не умолчаниями сортировки Jackson.
     */
    @JsonPropertyOrder({"id", "items", "subtotal", "eligibleSubtotal", "promo", "discount", "total"})
    record CartView(String id, List<LineView> items, String subtotal, String eligibleSubtotal,
            Optional<PromoCheckView> promo, String discount, String total) {

        static CartView of(PricedCart priced) {
            CartSnapshot cart = priced.cart();
            return new CartView(cart.id(), LineView.of(cart.lines()), cart.subtotal().toString(),
                    cart.eligibleSubtotal().toString(), priced.promo().map(PromoViews::promoCheck),
                    priced.discount().toString(), priced.total().toString());
        }
    }

    record PlaceOrderRequest(String cartId) {
    }

    record OrderView(String id, String cartId, List<LineView> items, String subtotal, String total, String createdAt) {

        static OrderView of(Order order) {
            return new OrderView(order.id(), order.cartId(), LineView.of(order.lines()), order.subtotal().toString(),
                    order.total().toString(), order.createdAt().toString());
        }
    }

    record ErrorView(String error, String detail) {
    }
}
