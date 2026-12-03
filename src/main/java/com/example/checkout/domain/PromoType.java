package com.example.checkout.domain;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Как промокод даёт скидку. Тип решает, какие значения допустимы, как значение пишется и как считается скидка.
 */
public enum PromoType {

    /**
     * Процент от суммы без акционных товаров: целое число от 1 до 100, пишется как {@code "10"}.
     */
    PERCENT {
        @Override
        public Optional<BigDecimal> value(String text) {
            Matcher digits = DIGITS.matcher(text);
            return Optional.of(digits).filter(Matcher::matches).map(match -> new BigDecimal(match.group(1)))
                    .filter(percent -> percent.signum() > 0 && percent.compareTo(WHOLE) <= 0);
        }

        /** Сумма без акционных товаров × процент / 100, HALF_EVEN до копеек. */
        @Override
        public Money discount(BigDecimal value, Money eligibleSubtotal) {
            return Money.of(eligibleSubtotal.amount().multiply(value).divide(WHOLE));
        }
    },

    /**
     * Фиксированная сумма в рублях: больше нуля, не больше двух знаков после точки, пишется как {@code "500.00"}.
     */
    FIXED {
        @Override
        public Optional<BigDecimal> value(String text) {
            return MoneyText.read(text).filter(Money::isPositive).map(Money::amount);
        }

        /** Сумма промокода, но не больше суммы без акционных товаров. */
        @Override
        public Money discount(BigDecimal value, Money eligibleSubtotal) {
            return Money.of(value.min(eligibleSubtotal.amount()));
        }
    };

    /** Ведущие нули, затем не больше трёх цифр: более длинное число не бывает от 1 до 100 и не читается вовсе. */
    private static final Pattern DIGITS = Pattern.compile("0*([0-9]{1,3})");
    private static final BigDecimal WHOLE = BigDecimal.valueOf(100);

    /**
     * Значение промокода этого типа; пусто, если текст не значение этого типа.
     */
    public abstract Optional<BigDecimal> value(String text);

    /**
     * Скидка этого типа от суммы без акционных товаров, до потолка {@link PromoDiscount}.
     *
     * @param value значение промокода этого типа
     */
    public abstract Money discount(BigDecimal value, Money eligibleSubtotal);
}
