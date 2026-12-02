package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PromoCodeFormatTest {

    @ParameterizedTest
    @CsvSource(value = {"summer10|SUMMER10", "' Summer10 '|SUMMER10", "'  '|''", "ab|AB", "' ВЕСНА 27 '|ВЕСНА 27"},
            delimiter = '|')
    void aCodeIsKeptWithoutSpacesAtTheEndsInUpperCase(String text, String code) {
        assertEquals(code, PromoCodeFormat.normalize(text));
    }

    @ParameterizedTest
    @CsvSource(value = {"abcd|ABCD", "' Summer10 '|SUMMER10", "A1b2C3d4E5f6G7h8I9j0|A1B2C3D4E5F6G7H8I9J0", "2027|2027"},
            delimiter = '|')
    void aWellFormedCodeIsFourToTwentyLatinLettersAndDigits(String text, String code) {
        assertEquals(Optional.of(code), PromoCodeFormat.wellFormed(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "A1B2C3D4E5F6G7H8I9J0K", "ВЕСНА27", "WINTER-20", "SALE 50", "", "   ", "summıt10"})
    void anyOtherTextIsNoCode(String text) {
        assertEquals(Optional.empty(), PromoCodeFormat.wellFormed(text));
    }
}
