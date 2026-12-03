package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.checkout.domain.Money;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PromoCodeValidatorTest {

    private final PromoCodeForm form = new PromoCodeForm();

    @Test
    void aValidRequestBecomesAPromoCodeThatNobodyHasUsed() {
        form.code = RequestField.of(" Summer10 ");
        PromoCode expected = new PromoCode("SUMMER10", PromoType.PERCENT, new BigDecimal("10"),
                LocalDate.parse("2027-06-01"), LocalDate.parse("2027-08-31"), 100, 0, Money.parse("1000"), true);
        assertEquals(expected, PromoCodeValidator.validate(form.draft()));
    }

    @Test
    void theValueIsReadByTheRuleOfItsType() {
        form.type = RequestField.of("FIXED");
        form.value = RequestField.of("99.9");
        assertEquals("99.90", PromoCodeValidator.validate(form.draft()).value().toPlainString());
        form.type = RequestField.of("PERCENT");
        refusedAt("value");
    }

    @Test
    void absentOptionalFieldsTakeTheirDefaults() {
        form.minOrderAmount = RequestField.absent();
        form.active = RequestField.absent();
        PromoCode promo = PromoCodeValidator.validate(form.draft());
        assertEquals(Money.ZERO, promo.minOrderAmount());
        assertEquals(true, promo.active());
    }

    @Test
    void givenOptionalFieldsAreKept() {
        form.minOrderAmount = RequestField.of("0");
        form.active = RequestField.of(Boolean.FALSE);
        PromoCode promo = PromoCodeValidator.validate(form.draft());
        assertEquals(Money.ZERO, promo.minOrderAmount());
        assertEquals(false, promo.active());
    }

    @Test
    void theLastDayMayBeTheFirstDay() {
        form.validTo = RequestField.of("2027-06-01");
        assertEquals(LocalDate.parse("2027-06-01"), PromoCodeValidator.validate(form.draft()).validTo());
    }

    @Test
    void oneUseIsTheSmallestLimit() {
        form.usageLimit = RequestField.of(1);
        assertEquals(1, PromoCodeValidator.validate(form.draft()).usageLimit());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidFields")
    void anInvalidFieldIsRefusedByItsName(String field, Consumer<PromoCodeForm> change) {
        change.accept(form);
        refusedAt(field);
    }

    @Test
    void theFirstInvalidFieldInTheOrderOfTheRequestIsNamed() {
        form.active = RequestField.malformed();
        refusedAt("active");
        form.minOrderAmount = RequestField.of("-1");
        refusedAt("minOrderAmount");
        form.usageLimit = RequestField.of(0);
        refusedAt("usageLimit");
        form.validTo = RequestField.of("2027-02-30");
        refusedAt("validTo");
        form.validFrom = RequestField.of("2027-6-1");
        refusedAt("validFrom");
        form.value = RequestField.of("0");
        refusedAt("value");
        form.type = RequestField.of("percent");
        refusedAt("type");
        form.code = RequestField.of("ab");
        refusedAt("code");
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                invalid("code", form -> form.code = RequestField.absent()),
                invalid("code", form -> form.code = RequestField.malformed()),
                invalid("code", form -> form.code = RequestField.of("abc")),
                invalid("code", form -> form.code = RequestField.of("WINTER-20")),
                invalid("type", form -> form.type = RequestField.absent()),
                invalid("type", form -> form.type = RequestField.of("AMOUNT")),
                invalid("type", form -> form.type = RequestField.of("percent")),
                invalid("value", form -> form.value = RequestField.absent()),
                invalid("value", form -> form.value = RequestField.of("101")),
                invalid("value", form -> {
                    form.type = RequestField.of("FIXED");
                    form.value = RequestField.of("1E+2147483647");
                }),
                invalid("value", form -> {
                    form.type = RequestField.of("FIXED");
                    form.value = RequestField.of("500.000");
                }),
                invalid("validFrom", form -> form.validFrom = RequestField.absent()),
                invalid("validFrom", form -> form.validFrom = RequestField.of("2027-06-31")),
                invalid("validFrom", form -> form.validFrom = RequestField.of("2027-6-1")),
                invalid("validFrom", form -> form.validFrom = RequestField.of("+2027-06-01")),
                invalid("validFrom", form -> form.validFrom = RequestField.of("01.06.2027")),
                invalid("validTo", form -> form.validTo = RequestField.absent()),
                invalid("validTo", form -> form.validTo = RequestField.of("2027-09-31")),
                invalid("validTo", form -> form.validTo = RequestField.of("2027-05-31")),
                invalid("usageLimit", form -> form.usageLimit = RequestField.absent()),
                invalid("usageLimit", form -> form.usageLimit = RequestField.malformed()),
                invalid("usageLimit", form -> form.usageLimit = RequestField.of(0)),
                invalid("usageLimit", form -> form.usageLimit = RequestField.of(-1)),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.malformed()),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.of("-0.01")),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.of("0.001")),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.of("much")),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.of("1E+2147483647")),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.of("1E3")),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.of("1000.000")),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.of(" 1000 ")),
                invalid("minOrderAmount", form -> form.minOrderAmount = RequestField.of("+1000")),
                invalid("active", form -> form.active = RequestField.malformed()));
    }

    private static Arguments invalid(String field, Consumer<PromoCodeForm> change) {
        return Arguments.of(field, change);
    }

    private void refusedAt(String field) {
        CheckoutException e = assertThrows(CheckoutException.class, () -> PromoCodeValidator.validate(form.draft()));
        assertEquals(CheckoutException.Kind.INVALID, e.kind());
        assertEquals(field, e.detail());
    }
}
