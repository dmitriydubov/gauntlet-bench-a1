package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PromoDiscountTest {

    private static final LocalDate MIDSUMMER = LocalDate.parse("2027-07-15");

    // Процент берётся от суммы без акционных товаров и округляется HALF_EVEN: 10.025 → 10.02, 10.035 → 10.04.
    @ParameterizedTest
    @CsvSource({
        "10, 1000.00, 1000.00, 100.00",
        "10, 1500.00, 1000.00, 100.00",
        "10, 100.25, 100.25, 10.02",
        "10, 100.35, 100.35, 10.04",
        "100, 2000.00, 600.00, 600.00"
    })
    void aPercentIsTakenFromTheAmountWithoutPromotionalProducts(String percent, String subtotal, String eligible,
            String discount) {
        assertEquals(Money.parse(discount), PromoDiscount.of(promo(PromoType.PERCENT, percent),
                Money.parse(subtotal), Money.parse(eligible)));
    }

    // FIXED не больше суммы без акционных товаров: на чае за 100.00 и акционной кружке за 900.00 — не больше 100.00.
    @ParameterizedTest
    @CsvSource({
        "500.00, 1000.00, 100.00, 100.00",
        "99.99, 1000.00, 100.00, 99.99",
        "100.01, 1000.00, 100.00, 100.00",
        "100.00, 1000.00, 100.00, 100.00"
    })
    void aFixedAmountIsNoMoreThanTheAmountWithoutPromotionalProducts(String value, String subtotal, String eligible,
            String discount) {
        assertEquals(Money.parse(discount), PromoDiscount.of(promo(PromoType.FIXED, value),
                Money.parse(subtotal), Money.parse(eligible)));
    }

    // Потолок — 30 % всей суммы корзины вместе с акционными товарами, с HALF_EVEN до копеек.
    @ParameterizedTest
    @CsvSource({
        "FIXED, 299.99, 1000.00, 1000.00, 299.99",
        "FIXED, 300.01, 1000.00, 1000.00, 300.00",
        "FIXED, 500.00, 1500.00, 1000.00, 450.00",
        "FIXED, 500.00, 1999.99, 1999.99, 500.00",
        "PERCENT, 50, 1000.00, 1000.00, 300.00",
        "PERCENT, 100, 1500.00, 1000.00, 450.00",
        "FIXED, 500.00, 100.25, 100.25, 30.08",
        "FIXED, 500.00, 100.35, 100.35, 30.10",
        "PERCENT, 30, 100.25, 100.25, 30.08",
        "FIXED, 500.00, 0.01, 0.01, 0.00"
    })
    void theDiscountIsNoMoreThanThirtyPercentOfTheWholeCart(PromoType type, String value, String subtotal,
            String eligible, String discount) {
        assertEquals(Money.parse(discount), PromoDiscount.of(promo(type, value), Money.parse(subtotal),
                Money.parse(eligible)));
    }

    // Сумма корзины бывает не больше нуля только при отрицательном количестве товара; скидка тогда — 0.00.
    @ParameterizedTest
    @CsvSource({"FIXED, 500.00, 0.00, 100.00", "FIXED, 500.00, -100.00, 100.00", "PERCENT, 10, -0.01, 1000.00",
        "FIXED, 500.00, 900.00, -100.00"})
    void theDiscountIsNeverNegative(PromoType type, String value, String subtotal, String eligible) {
        assertEquals(Money.ZERO, PromoDiscount.of(promo(type, value), Money.parse(subtotal), Money.parse(eligible)));
    }

    private static PromoCode promo(PromoType type, String value) {
        return new PromoCode("CODE1", type, new BigDecimal(value), MIDSUMMER, MIDSUMMER, 100, 0, Money.ZERO, true);
    }
}
