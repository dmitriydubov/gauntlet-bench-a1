package com.example.checkout.domain;

import java.math.BigDecimal;

/**
 * Скидка по применимому промокоду: скидка его типа, но не больше 30 % суммы всей корзины вместе с акционными
 * товарами и не меньше нуля. Потолок, как и все суммы сервиса, округляется HALF_EVEN до копеек.
 */
public final class PromoDiscount {

    /** Доля суммы корзины, больше которой скидка по промокоду не бывает. */
    private static final BigDecimal CAP_SHARE = new BigDecimal("0.30");

    private PromoDiscount() {
    }

    /**
     * @param subtotal сумма всей корзины
     * @param eligibleSubtotal сумма корзины без акционных товаров
     */
    public static Money of(PromoCode promo, Money subtotal, Money eligibleSubtotal) {
        BigDecimal byType = promo.type().discount(promo.value(), eligibleSubtotal).amount();
        BigDecimal cap = Money.of(subtotal.amount().multiply(CAP_SHARE)).amount();
        return Money.of(byType.min(cap).max(BigDecimal.ZERO));
    }
}
