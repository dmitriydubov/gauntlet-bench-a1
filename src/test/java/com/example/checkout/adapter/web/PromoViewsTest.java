package com.example.checkout.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.checkout.adapter.web.PromoViews.PromoCheckView;
import com.example.checkout.adapter.web.PromoViews.PromoCodeView;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoReason;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PromoViewsTest {

    @Test
    void aPercentPromoCodeIsWrittenWithAWholeValue() {
        PromoCode promo = new PromoCode("SUMMER10", PromoType.PERCENT, new BigDecimal("10"),
                LocalDate.parse("2027-06-01"), LocalDate.parse("2027-08-31"), 100, 3, Money.parse("1000"), true);
        assertEquals(new PromoCodeView("SUMMER10", "PERCENT", "10", "2027-06-01", "2027-08-31", 100, 3, "1000.00", true),
                PromoViews.promoCode(promo));
    }

    @Test
    void aFixedPromoCodeIsWrittenWithKopecks() {
        PromoCode promo = new PromoCode("WELCOME", PromoType.FIXED, Money.parse("500").amount(),
                LocalDate.parse("2027-01-01"), LocalDate.parse("2027-12-31"), 1, 0, Money.ZERO, false);
        assertEquals(new PromoCodeView("WELCOME", "FIXED", "500.00", "2027-01-01", "2027-12-31", 1, 0, "0.00", false),
                PromoViews.promoCode(promo));
    }

    @Test
    void aCheckIsApplicableExactlyWhenThereIsNoReason() {
        assertEquals(new PromoCheckView("SUMMER10", true, Optional.empty()),
                PromoViews.promoCheck(new PromoCheck("SUMMER10", Optional.empty())));
        assertEquals(new PromoCheckView("AB", false, Optional.of(PromoReason.UNKNOWN_CODE)),
                PromoViews.promoCheck(new PromoCheck("AB", Optional.of(PromoReason.UNKNOWN_CODE))));
    }
}
