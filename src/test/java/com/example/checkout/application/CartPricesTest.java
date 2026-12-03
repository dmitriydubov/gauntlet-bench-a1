package com.example.checkout.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.Money;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.Product;
import com.example.checkout.domain.PromoCheck;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoReason;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CartPricesTest {

    private static final Product TEA = new Product("TEA-1000", "Tea", Money.parse("1000.00"), false);

    private final PromoCodeShelf shelf = new PromoCodeShelf();

    @Test
    void aCartWithoutACodeIsPricedWithoutDiscount() {
        CartSnapshot cart = teaCart(false);
        PricedCart priced = prices("2027-07-15T09:00:00Z").price(cart);
        assertEquals(new PricedCart(cart, Optional.empty(), Money.ZERO, Money.parse("1000.00")), priced);
    }

    @Test
    void thePinnedCodeIsCheckedOnTheDateOfTheRequestInMoscow() {
        shelf.put(summer10(true));
        CartSnapshot cart = teaCart(true);
        assertEquals(Money.parse("100.00"), prices("2027-08-31T20:59:00Z").price(cart).discount());
        PricedCart expired = prices("2027-08-31T21:00:00Z").price(cart);
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.of(PromoReason.EXPIRED))), expired.promo());
        assertEquals(Money.ZERO, expired.discount());
    }

    // Промокод читается из справочника при каждом расчёте: изменения в справочнике видны в следующем ответе.
    @Test
    void thePinnedCodeIsReadFromTheCatalogueEveryTime() {
        shelf.put(summer10(true));
        CartSnapshot cart = teaCart(true);
        CartPrices prices = prices("2027-07-15T09:00:00Z");
        assertEquals(Money.parse("100.00"), prices.price(cart).discount());
        shelf.put(summer10(false));
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.of(PromoReason.INACTIVE))),
                prices.price(cart).promo());
        shelf.remove("SUMMER10");
        PricedCart missing = prices.price(cart);
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.of(PromoReason.UNKNOWN_CODE))), missing.promo());
        assertEquals(Money.parse("1000.00"), missing.total());
    }

    // Дату применимости можно передать явно: цена заказа считается на дату своего момента, а не по второму чтению
    // часов.
    @Test
    void theCartIsPricedOnTheDateGivenWhateverTheClockSays() {
        shelf.put(summer10(true));
        CartSnapshot cart = teaCart(true);
        CartPrices prices = prices("2027-07-15T09:00:00Z");
        PricedCart expired = prices.price(cart, LocalDate.parse("2027-09-01"));
        assertEquals(Optional.of(new PromoCheck("SUMMER10", Optional.of(PromoReason.EXPIRED))), expired.promo());
        assertEquals(Money.parse("100.00"), prices.price(cart, LocalDate.parse("2027-08-31")).discount());
    }

    private CartPrices prices(String now) {
        return new CartPrices(new PromoCodeService(shelf), Clock.fixed(Instant.parse(now), ZoneOffset.UTC));
    }

    private static CartSnapshot teaCart(boolean pinned) {
        Cart cart = new Cart("c1");
        cart.add(TEA, 1);
        if (pinned) {
            cart.pinPromoCode(summer10(true), LocalDate.parse("2027-07-15"));
        }
        return cart.snapshot();
    }

    private static PromoCode summer10(boolean active) {
        return new PromoCode("SUMMER10", PromoType.PERCENT, BigDecimal.TEN, LocalDate.parse("2027-06-01"),
                LocalDate.parse("2027-08-31"), 100, 0, Money.ZERO, active);
    }
}
