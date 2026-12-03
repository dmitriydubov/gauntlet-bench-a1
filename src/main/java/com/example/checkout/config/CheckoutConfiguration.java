package com.example.checkout.config;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryIdempotencyKeyRepository;
import com.example.checkout.adapter.memory.InMemoryOrderRepository;
import com.example.checkout.adapter.memory.InMemoryProductCatalog;
import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.application.CartPrices;
import com.example.checkout.application.CartRepository;
import com.example.checkout.application.CartService;
import com.example.checkout.application.CatalogService;
import com.example.checkout.application.IdGenerator;
import com.example.checkout.application.IdempotencyKeyRepository;
import com.example.checkout.application.OrderRepository;
import com.example.checkout.application.ProductCatalog;
import com.example.checkout.application.PromoCheckService;
import com.example.checkout.application.PromoCodeRepository;
import com.example.checkout.application.PromoCodeService;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Сборка приложения: сервисы — обычные классы, адаптеры выбираются здесь. Время берётся только из бина
 * {@link Clock}, чтобы тест мог его подменить. Сервисы цены и промокода корзины собирает
 * {@link CartPromoConfiguration}, сервисы заказа — {@link OrderConfiguration}.
 */
@Configuration
class CheckoutConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    IdGenerator idGenerator() {
        return () -> UUID.randomUUID().toString();
    }

    @Bean
    ProductCatalog productCatalog() {
        return new InMemoryProductCatalog();
    }

    @Bean
    CartRepository cartRepository() {
        return new InMemoryCartRepository();
    }

    @Bean
    OrderRepository orderRepository() {
        return new InMemoryOrderRepository();
    }

    @Bean
    PromoCodeRepository promoCodeRepository() {
        return new InMemoryPromoCodeRepository();
    }

    @Bean
    IdempotencyKeyRepository idempotencyKeyRepository() {
        return new InMemoryIdempotencyKeyRepository();
    }

    @Bean
    CatalogService catalogService(ProductCatalog catalog) {
        return new CatalogService(catalog);
    }

    @Bean
    CartService cartService(CartRepository carts, ProductCatalog catalog, IdGenerator ids, CartPrices prices) {
        return new CartService(carts, catalog, ids, prices);
    }

    @Bean
    PromoCodeService promoCodeService(PromoCodeRepository promoCodes) {
        return new PromoCodeService(promoCodes);
    }

    @Bean
    PromoCheckService promoCheckService(CartRepository carts, PromoCodeService promoCodes, Clock clock) {
        return new PromoCheckService(carts, promoCodes, clock);
    }
}
