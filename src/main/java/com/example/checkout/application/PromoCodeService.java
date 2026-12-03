package com.example.checkout.application;

import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoCodeFormat;
import java.util.Optional;

/**
 * The catalogue of promo codes: creating one and looking it up by its code, whatever the case and the spaces at the
 * ends.
 */
public final class PromoCodeService {

    private final PromoCodeRepository promoCodes;

    public PromoCodeService(PromoCodeRepository promoCodes) {
        this.promoCodes = promoCodes;
    }

    /**
     * Creates a promo code nobody has used yet. An invalid field is refused before a code that is already there.
     */
    public PromoCode create(PromoCodeDraft draft) {
        PromoCode promoCode = PromoCodeValidator.validate(draft);
        if (!promoCodes.add(promoCode)) {
            throw CheckoutException.conflict("DUPLICATE_CODE", promoCode.code());
        }
        return promoCode;
    }

    public PromoCode get(String code) {
        return find(code).orElseThrow(() -> CheckoutException.notFound("promo code", PromoCodeFormat.normalize(code)));
    }

    /**
     * The promo code asked for; empty when there is none, a code of the wrong format included.
     */
    public Optional<PromoCode> find(String code) {
        return PromoCodeFormat.wellFormed(code).flatMap(promoCodes::find);
    }
}
