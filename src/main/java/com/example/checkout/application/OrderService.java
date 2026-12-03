package com.example.checkout.application;

import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.Order;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.PromoCheck;

/**
 * Заказы: оформление из корзины и чтение. Заказ строится из цены заказа целиком до засчёта использования
 * промокода, а после засчёта остаётся только сохранить его: отказ по любому правилу ничего не засчитывает.
 * Корзина после заказа не меняется, промокод остаётся закреплённым.
 */
public final class OrderService {

    private final OrderPricing pricing;
    private final PromoCodeUsage usage;
    private final OrderRepository orders;
    private final IdGenerator ids;

    public OrderService(OrderPricing pricing, PromoCodeUsage usage, OrderRepository orders, IdGenerator ids) {
        this.pricing = pricing;
        this.usage = usage;
        this.orders = orders;
        this.ids = ids;
    }

    /**
     * Оформляет новый заказ корзины. Отказы — как у цены заказа, и ещё 422 {@code PROMO_NOT_APPLICABLE}
     * {@code USAGE_LIMIT_REACHED}, если последнее использование промокода забрал одновременный заказ.
     */
    public Order place(String cartId) {
        OrderQuote quote = pricing.quote(cartId);
        Order order = order(ids.next(), quote);
        usage.count(quote);
        orders.save(order);
        return order;
    }

    public Order get(String orderId) {
        return orders.find(orderId).orElseThrow(() -> CheckoutException.notFound("order", orderId));
    }

    private static Order order(String id, OrderQuote quote) {
        PricedCart priced = quote.priced();
        CartSnapshot cart = priced.cart();
        return new Order(id, cart.id(), cart.lines(), cart.subtotal(), priced.promo().map(PromoCheck::code),
                priced.discount(), priced.total(), quote.at());
    }
}
