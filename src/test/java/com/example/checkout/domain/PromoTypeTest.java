package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PromoTypeTest {

    @ParameterizedTest
    @CsvSource({"1, 1", "100, 100", "10, 10", "010, 10", "0010, 10", "0001, 1"})
    void aPercentIsAWholeNumberFromOneToAHundred(String text, String written) {
        BigDecimal value = PromoType.PERCENT.value(text).orElseThrow();
        assertEquals(written, value.toPlainString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "000", "101", "1000", "0101", "10.5", "10.0", "-5", "", " 10", "ten", "1e2"})
    void aPercentOutsideOneToAHundredIsNoValue(String text) {
        assertEquals(Optional.empty(), PromoType.PERCENT.value(text));
    }

    @ParameterizedTest
    @CsvSource({"500, 500.00", "0.01, 0.01", "99.9, 99.90", "101, 101.00"})
    void aFixedAmountIsPositiveRoublesWithKopecks(String text, String written) {
        BigDecimal value = PromoType.FIXED.value(text).orElseThrow();
        assertEquals(written, value.toPlainString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "10.005", "10.500", "+500", " 500 ", "abc", "", "5E2", "1E+2147483647"})
    void aFixedAmountThatIsNotPositiveRoublesIsNoValue(String text) {
        assertEquals(Optional.empty(), PromoType.FIXED.value(text));
    }

    @Test
    void aVeryLongPercentIsRefusedWithoutReadingItAsANumber() {
        String digits = "9".repeat(5_000_000);
        assertTimeoutPreemptively(Duration.ofSeconds(2),
                () -> assertEquals(Optional.empty(), PromoType.PERCENT.value(digits)));
    }

    @Test
    void leadingZerosOfAPercentAreSkippedWithoutReadingThemAsANumber() {
        String padded = "0".repeat(5_000_000) + "100";
        assertTimeoutPreemptively(Duration.ofSeconds(2),
                () -> assertEquals("100", PromoType.PERCENT.value(padded).orElseThrow().toPlainString()));
    }

    @Test
    void theTypesAreNamedAsInTheApi() {
        assertEquals("PERCENT", PromoType.PERCENT.name());
        assertEquals("FIXED", PromoType.FIXED.name());
    }
}
