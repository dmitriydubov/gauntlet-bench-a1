package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PromoReasonTest {

    private static final LocalDate MIDSUMMER = LocalDate.parse("2027-07-15");
    private static final Money ENOUGH = Money.parse("1000.00");

    @Test
    void theReasonsGoInTheOrderOfTheApi() {
        assertEquals(List.of(PromoReason.UNKNOWN_CODE, PromoReason.INACTIVE, PromoReason.NOT_STARTED,
                PromoReason.EXPIRED, PromoReason.USAGE_LIMIT_REACHED, PromoReason.NO_ELIGIBLE_ITEMS,
                PromoReason.MIN_ORDER_NOT_MET), List.of(PromoReason.values()));
    }

    @Test
    void anActiveCodeInItsDatesWithinItsLimitAndAnEnoughCartApplies() {
        assertEquals(Optional.empty(), PromoReason.first(promo(true, 99), MIDSUMMER, ENOUGH));
    }

    @Test
    void anInactiveCodeDoesNotApply() {
        assertEquals(Optional.of(PromoReason.INACTIVE), PromoReason.first(promo(false, 0), MIDSUMMER, ENOUGH));
    }

    @ParameterizedTest
    @CsvSource({"2027-05-31, NOT_STARTED", "2027-06-01, ''", "2027-08-31, ''", "2027-09-01, EXPIRED"})
    void bothDatesAreIncluded(String today, String reason) {
        assertEquals(reasonOf(reason), PromoReason.first(promo(true, 0), LocalDate.parse(today), ENOUGH));
    }

    @Test
    void aCodeUsedUpToItsLimitDoesNotApply() {
        assertEquals(Optional.of(PromoReason.USAGE_LIMIT_REACHED), PromoReason.first(promo(true, 100), MIDSUMMER, ENOUGH));
        assertEquals(Optional.of(PromoReason.USAGE_LIMIT_REACHED), PromoReason.first(promo(true, 101), MIDSUMMER, ENOUGH));
    }

    @ParameterizedTest
    @CsvSource({"0.00, NO_ELIGIBLE_ITEMS", "0.01, MIN_ORDER_NOT_MET", "999.99, MIN_ORDER_NOT_MET", "1000.00, ''",
        "1000.01, ''"})
    void theAmountWithoutPromotionalProductsIsComparedWithTheMinimum(String eligible, String reason) {
        assertEquals(reasonOf(reason), PromoReason.first(promo(true, 0), MIDSUMMER, Money.parse(eligible)));
    }

    @Test
    void anEmptyCartHasNoEligibleItemsEvenWithoutAMinimum() {
        PromoCode noMinimum = new PromoCode("FREE", PromoType.FIXED, new BigDecimal("1.00"), MIDSUMMER, MIDSUMMER, 1, 0,
                Money.ZERO, true);
        assertEquals(Optional.of(PromoReason.NO_ELIGIBLE_ITEMS), PromoReason.first(noMinimum, MIDSUMMER, Money.ZERO));
        assertEquals(Optional.empty(), PromoReason.first(noMinimum, MIDSUMMER, Money.parse("0.01")));
    }

    @ParameterizedTest
    @CsvSource({
        "false, 2027-09-01, 100, 0.00, INACTIVE",
        "false, 2027-05-31, 0, 0.00, INACTIVE",
        "true, 2027-05-31, 100, 0.00, NOT_STARTED",
        "true, 2027-09-01, 100, 0.00, EXPIRED",
        "true, 2027-07-15, 100, 0.00, USAGE_LIMIT_REACHED",
        "true, 2027-07-15, 0, 0.00, NO_ELIGIBLE_ITEMS"
    })
    void theFirstReasonInTheOrderWins(boolean active, String today, int used, String eligible, String reason) {
        assertEquals(reasonOf(reason),
                PromoReason.first(promo(active, used), LocalDate.parse(today), Money.parse(eligible)));
    }

    @Test
    void aCodeMissingFromTheCatalogueIsUnknown() {
        assertEquals(Optional.of(PromoReason.UNKNOWN_CODE), PromoReason.first(Optional.empty(), MIDSUMMER, ENOUGH));
    }

    @Test
    void aCodeFoundInTheCatalogueIsCheckedByItsRules() {
        assertEquals(Optional.empty(), PromoReason.first(Optional.of(promo(true, 0)), MIDSUMMER, ENOUGH));
        assertEquals(Optional.of(PromoReason.INACTIVE),
                PromoReason.first(Optional.of(promo(false, 0)), MIDSUMMER, ENOUGH));
    }

    private static PromoCode promo(boolean active, int used) {
        return new PromoCode("SUMMER10", PromoType.PERCENT, BigDecimal.TEN, LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), 100, used, Money.parse("1000"), active);
    }

    private static Optional<PromoReason> reasonOf(String name) {
        return Optional.of(name).filter(text -> !text.isEmpty()).map(PromoReason::valueOf);
    }
}
