package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class MoneyTextTest {

    @Test
    void anAmountIsReadByTheRulesOfMoney() {
        assertEquals(Optional.of(Money.parse("99.90")), MoneyText.read(" 99.9 "));
        assertEquals(Optional.of(Money.ZERO), MoneyText.read("0"));
    }

    @Test
    void aTextThatIsNotAnAmountIsNothing() {
        assertEquals(Optional.empty(), MoneyText.read("10.005"));
        assertEquals(Optional.empty(), MoneyText.read("ten"));
        assertEquals(Optional.empty(), MoneyText.read(""));
    }
}
