package com.example.checkout.application;

import com.example.checkout.domain.PromoCode;
import java.util.Optional;

/**
 * Where the promo codes are kept, by their code in upper case.
 */
public interface PromoCodeRepository {

    /**
     * Adds a new promo code; {@code false} when a promo code with this code is already there (nothing changes then).
     * Of several concurrent additions of one code exactly one succeeds.
     */
    boolean add(PromoCode promoCode);

    Optional<PromoCode> find(String code);
}
