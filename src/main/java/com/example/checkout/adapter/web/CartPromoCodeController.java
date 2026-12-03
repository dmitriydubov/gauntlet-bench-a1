package com.example.checkout.adapter.web;

import com.example.checkout.adapter.web.ApiViews.CartView;
import com.example.checkout.application.CartPromoCodeService;
import java.util.Map;
import java.util.Optional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Промокод корзины: применение и снятие. Ответ — корзина с ценой, как у остальных запросов корзины. Тело без поля
 * {@code code}, запрос без тела, тело {@code null} и {@code code} не строкой отклоняются с полем {@code code}: тело
 * {@code null}, как и {@code null} в поле, значит отсутствие. Другое тело, которое не читается как JSON-объект,
 * отклоняется с подробностью {@code body}.
 */
@RestController
@RequestMapping("/api/carts/{cartId}/promo-code")
class CartPromoCodeController {

    private final CartPromoCodeService promoCodes;

    CartPromoCodeController(CartPromoCodeService promoCodes) {
        this.promoCodes = promoCodes;
    }

    @PostMapping
    CartView apply(@PathVariable String cartId, @RequestBody(required = false) Map<String, Object> body) {
        String code = PromoCodeRequests.code(Optional.ofNullable(body)).required("code");
        return CartView.of(promoCodes.apply(cartId, code));
    }

    @DeleteMapping
    CartView remove(@PathVariable String cartId) {
        return CartView.of(promoCodes.remove(cartId));
    }
}
