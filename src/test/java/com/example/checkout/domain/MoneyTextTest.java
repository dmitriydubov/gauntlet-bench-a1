package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyTextTest {

    @Test
    void anAmountIsReadByTheRulesOfMoney() {
        assertEquals(Optional.of(Money.parse("99.90")), MoneyText.read(" 99.9 "));
        assertEquals(Optional.of(Money.ZERO), MoneyText.read("0"));
        assertEquals(Optional.of(Money.parse("10.50")), MoneyText.read("10.500"));
        assertEquals(Optional.of(Money.parse("-0.01")), MoneyText.read("-0.01"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.005", "ten", "", "   ", "5E2", "1e3", "1E+2147483647", "1E-2", ".5", "10.", "1 000"})
    void aTextThatIsNotAPlainAmountIsNothing(String text) {
        assertEquals(Optional.empty(), MoneyText.read(text));
    }

    @Test
    void anAmountIsAtMostAsLongAsAJsonNumber() {
        String longest = "1".repeat(1000);
        assertEquals(Optional.of(Money.of(new BigDecimal(longest))), MoneyText.read(longest));
        assertEquals(Optional.empty(), MoneyText.read("1".repeat(1001)));
        assertEquals(Optional.empty(), MoneyText.read("1" + "0".repeat(997) + ".00"));
    }

    @Test
    void aVeryLongTextIsRefusedWithoutReadingItAsANumber() {
        String digits = "9".repeat(5_000_000);
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> assertEquals(Optional.empty(), MoneyText.read(digits)));
    }
}
