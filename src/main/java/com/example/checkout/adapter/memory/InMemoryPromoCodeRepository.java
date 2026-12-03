package com.example.checkout.adapter.memory;

import com.example.checkout.application.PromoCodeRepository;
import com.example.checkout.domain.PromoCode;

/**
 * Promo codes in memory by their code; they live as long as the process.
 */
public final class InMemoryPromoCodeRepository extends InMemoryUniqueStore<PromoCode> implements PromoCodeRepository {

    public InMemoryPromoCodeRepository() {
        super(PromoCode::code);
    }
}
