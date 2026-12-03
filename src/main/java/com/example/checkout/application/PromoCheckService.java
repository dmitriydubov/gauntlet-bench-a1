package com.example.checkout.application;

import com.example.checkout.domain.Cart;
import com.example.checkout.domain.PromoCalendar;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCodeFormat;
import com.example.checkout.domain.PromoReason;
import java.time.Clock;
import java.util.Optional;

/**
 * Tells whether a promo code applies to a cart now, without changing the cart or the promo code.
 */
public final class PromoCheckService {

    private final CartRepository carts;
    private final PromoCodeService promoCodes;
    private final Clock clock;

    public PromoCheckService(CartRepository carts, PromoCodeService promoCodes, Clock clock) {
        this.carts = carts;
        this.promoCodes = promoCodes;
        this.clock = clock;
    }

    /**
     * Checks the code against the cart. An empty code is refused before the cart is looked for.
     */
    public PromoCheck check(String cartId, String code) {
        String asked = PromoCodeFormat.normalize(code);
        if (asked.isEmpty()) {
            throw CheckoutException.invalid("code");
        }
        Cart cart = carts.find(cartId).orElseThrow(() -> CheckoutException.notFound("cart", cartId));
        Optional<PromoReason> reason = promoCodes.find(code)
                .map(promo -> PromoReason.first(promo, PromoCalendar.today(clock), cart.eligibleSubtotal()))
                .orElse(Optional.of(PromoReason.UNKNOWN_CODE));
        return new PromoCheck(asked, reason);
    }
}
