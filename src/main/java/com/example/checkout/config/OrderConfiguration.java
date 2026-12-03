package com.example.checkout.config;

import com.example.checkout.application.CartPrices;
import com.example.checkout.application.CartRepository;
import com.example.checkout.application.IdGenerator;
import com.example.checkout.application.IdempotencyKeyRepository;
import com.example.checkout.application.IdempotentOrders;
import com.example.checkout.application.OrderPricing;
import com.example.checkout.application.OrderRepository;
import com.example.checkout.application.OrderService;
import com.example.checkout.application.PromoCodeRepository;
import com.example.checkout.application.PromoCodeUsage;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Сервисы заказа: цена заказа, засчёт использования промокода, оформление заказа и оформление с ключом повтора.
 */
@Configuration
class OrderConfiguration {

    @Bean
    OrderPricing orderPricing(CartRepository carts, CartPrices prices, Clock clock) {
        return new OrderPricing(carts, prices, clock);
    }

    @Bean
    PromoCodeUsage promoCodeUsage(PromoCodeRepository promoCodes) {
        return new PromoCodeUsage(promoCodes);
    }

    @Bean
    OrderService orderService(OrderPricing pricing, PromoCodeUsage usage, OrderRepository orders, IdGenerator ids) {
        return new OrderService(pricing, usage, orders, ids);
    }

    @Bean
    IdempotentOrders idempotentOrders(OrderService orders, IdempotencyKeyRepository keys) {
        return new IdempotentOrders(orders, keys);
    }
}
