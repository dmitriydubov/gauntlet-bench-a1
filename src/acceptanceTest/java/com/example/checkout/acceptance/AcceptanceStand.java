package com.example.checkout.acceptance;

import com.example.checkout.adapter.memory.InMemoryCartRepository;
import com.example.checkout.adapter.memory.InMemoryOrderRepository;
import com.example.checkout.adapter.memory.InMemoryProductCatalog;
import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.application.CartRepository;
import com.example.checkout.application.OrderRepository;
import com.example.checkout.application.ProductCatalog;
import com.example.checkout.application.PromoCodeRepository;
import io.cucumber.spring.ScenarioScope;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

/**
 * The beans the stand puts in front of the application: a clock the scenarios set, stores that start empty in every
 * scenario, and the state of one scenario.
 */
@TestConfiguration(proxyBeanMethods = false)
class AcceptanceStand {

    @Bean
    @Primary
    StandClock standClock() {
        return new StandClock();
    }

    @Bean
    FreshStores freshStores() {
        return new FreshStores();
    }

    @Bean
    @Primary
    ProductCatalog freshProductCatalog(FreshStores stores) {
        return stores.of(ProductCatalog.class, InMemoryProductCatalog::new);
    }

    @Bean
    @Primary
    CartRepository freshCartRepository(FreshStores stores) {
        return stores.of(CartRepository.class, InMemoryCartRepository::new);
    }

    @Bean
    @Primary
    OrderRepository freshOrderRepository(FreshStores stores) {
        return stores.of(OrderRepository.class, InMemoryOrderRepository::new);
    }

    @Bean
    @Primary
    PromoCodeRepository freshPromoCodeRepository(FreshStores stores) {
        return stores.of(PromoCodeRepository.class, InMemoryPromoCodeRepository::new);
    }

    @Bean
    @ScenarioScope
    Stand stand(Environment environment) {
        return new Stand(environment.getRequiredProperty("local.server.port", Integer.class));
    }
}
