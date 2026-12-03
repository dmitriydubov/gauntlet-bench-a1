package com.example.checkout.application;

import com.example.checkout.domain.Cart;
import com.example.checkout.domain.PromoCalendar;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCodeFormat;
import com.example.checkout.domain.PromoReason;
import java.time.Clock;

/**
 * Говорит, применим ли промокод к корзине сейчас, не меняя ни корзину, ни промокод.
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
     * Проверяет код по корзине. Пустой код отклоняется раньше, чем ищется корзина.
     */
    public PromoCheck check(String cartId, String code) {
        String asked = PromoCodeFormat.normalize(code);
        if (asked.isEmpty()) {
            throw CheckoutException.invalid("code");
        }
        Cart cart = carts.find(cartId).orElseThrow(() -> CheckoutException.notFound("cart", cartId));
        return new PromoCheck(asked,
                PromoReason.first(promoCodes.find(code), PromoCalendar.today(clock), cart.eligibleSubtotal()));
    }
}
