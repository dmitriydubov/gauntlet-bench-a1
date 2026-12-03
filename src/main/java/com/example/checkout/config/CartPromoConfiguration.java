package com.example.checkout.config;

import com.example.checkout.application.CartPrices;
import com.example.checkout.application.CartPromoCodeService;
import com.example.checkout.application.CartRepository;
import com.example.checkout.application.PromoCodeService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Сервисы корзины, которым нужны справочник промокодов и часы: цена корзины и промокод корзины.
 */
@Configuration
class CartPromoConfiguration {

    @Bean
    CartPrices cartPrices(PromoCodeService promoCodes, Clock clock) {
        return new CartPrices(promoCodes, clock);
    }

    @Bean
    CartPromoCodeService cartPromoCodeService(CartRepository carts, PromoCodeService promoCodes, Clock clock) {
        return new CartPromoCodeService(carts, promoCodes, clock);
    }
}
