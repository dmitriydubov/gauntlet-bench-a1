package com.example.checkout.application;

import com.example.checkout.domain.Cart;
import com.example.checkout.domain.CartPricing;
import com.example.checkout.domain.CartSnapshot;
import com.example.checkout.domain.PricedCart;
import com.example.checkout.domain.PromoCalendar;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoCodeFormat;
import com.example.checkout.domain.PromoCodePinning;
import com.example.checkout.domain.PromoReason;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Промокод корзины: закрепление применимого промокода вместо прежнего и снятие. Применение не засчитывает
 * использование промокода и справочник не меняет: использование засчитывает заказ.
 */
public final class CartPromoCodeService {

    private static final String CODE_FIELD = "code";
    private static final String NOT_APPLICABLE = "PROMO_NOT_APPLICABLE";

    private final CartRepository carts;
    private final PromoCodeService promoCodes;
    private final Clock clock;

    public CartPromoCodeService(CartRepository carts, PromoCodeService promoCodes, Clock clock) {
        this.carts = carts;
        this.promoCodes = promoCodes;
        this.clock = clock;
    }

    /**
     * Закрепляет промокод за корзиной. Отказы по порядку: пустой код — 400 с полем {@code code}, нет корзины — 404,
     * промокод не применим — 422 с причиной, и корзина не меняется. Промокод и дату запрос читает один раз, до
     * проверки, а ответ строит по снимку, взятому вместе с закреплением.
     */
    public PricedCart apply(String cartId, String code) {
        if (PromoCodeFormat.normalize(code).isEmpty()) {
            throw CheckoutException.invalid(CODE_FIELD);
        }
        LocalDate today = PromoCalendar.today(clock);
        Cart cart = find(cartId);
        PromoCode promo = promoCodes.find(code).orElseThrow(() -> notApplicable(PromoReason.UNKNOWN_CODE));
        PromoCodePinning pinning = cart.pinPromoCode(promo, today);
        Optional<PromoReason> refusal = pinning.refusal();
        if (refusal.isPresent()) {
            throw notApplicable(refusal.get());
        }
        carts.save(cart);
        return CartPricing.price(pinning.cart(), Optional.of(promo), today);
    }

    /**
     * Снимает промокод с корзины, в том числе если его не было.
     */
    public PricedCart remove(String cartId) {
        LocalDate today = PromoCalendar.today(clock);
        Cart cart = find(cartId);
        CartSnapshot removed = cart.unpinPromoCode();
        carts.save(cart);
        return CartPricing.price(removed, Optional.empty(), today);
    }

    private Cart find(String cartId) {
        return carts.find(cartId).orElseThrow(() -> CheckoutException.notFound("cart", cartId));
    }

    private static CheckoutException notApplicable(PromoReason reason) {
        return CheckoutException.unprocessable(NOT_APPLICABLE, reason.name());
    }
}
