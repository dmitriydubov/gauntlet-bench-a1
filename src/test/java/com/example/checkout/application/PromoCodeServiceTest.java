package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.adapter.memory.InMemoryPromoCodeRepository;
import com.example.checkout.domain.PromoCode;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PromoCodeServiceTest {

    private final PromoCodeService promoCodes = new PromoCodeService(new InMemoryPromoCodeRepository());
    private final PromoCodeForm form = new PromoCodeForm();

    @Test
    void aCreatedPromoCodeIsFoundByItsCode() {
        PromoCode created = promoCodes.create(form.draft());
        assertEquals("SUMMER10", created.code());
        assertEquals(created, promoCodes.get("SUMMER10"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SUMMER10", "summer10", " sUmMeR10 "})
    void aPromoCodeIsReadWhateverTheCaseAndTheSpacesAtTheEnds(String code) {
        PromoCode created = promoCodes.create(form.draft());
        assertEquals(created, promoCodes.get(code));
        assertEquals(Optional.of(created), promoCodes.find(code));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SUMMER10", "summer10", " sUMMER10 "})
    void theSameCodeAgainIsAConflictAndTheFirstPromoCodeStays(String code) {
        PromoCode first = promoCodes.create(form.draft());
        form.code = RequestField.of(code);
        form.value = RequestField.of("25");
        CheckoutException e = assertThrows(CheckoutException.class, () -> promoCodes.create(form.draft()));
        assertEquals(CheckoutException.Kind.CONFLICT, e.kind());
        assertEquals("DUPLICATE_CODE", e.code());
        assertEquals("SUMMER10", e.detail());
        assertEquals(first, promoCodes.get("SUMMER10"));
    }

    @Test
    void anInvalidFieldIsReportedBeforeTheSameCode() {
        promoCodes.create(form.draft());
        form.usageLimit = RequestField.of(0);
        CheckoutException e = assertThrows(CheckoutException.class, () -> promoCodes.create(form.draft()));
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals("usageLimit", e.detail());
    }

    @ParameterizedTest
    @CsvSource({"winter20, promo code WINTER20", "' summer1 ', promo code SUMMER1", "ab, promo code AB",
        "весна27, promo code ВЕСНА27"})
    void anUnknownCodeIsNotFound(String code, String detail) {
        promoCodes.create(form.draft());
        CheckoutException e = assertThrows(CheckoutException.class, () -> promoCodes.get(code));
        assertEquals(CheckoutException.Kind.NOT_FOUND, e.kind());
        assertEquals(detail, e.detail());
    }

    @Test
    void aCodeOfOtherLettersIsUnknownEvenWhenItsUpperCaseIsLatin() {
        form.code = RequestField.of("SUMMIT10");
        promoCodes.create(form.draft());
        assertEquals(Optional.empty(), promoCodes.find("summıt10"));
    }
}
