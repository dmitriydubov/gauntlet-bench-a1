package com.example.checkout.adapter.web;

import com.example.checkout.adapter.web.PromoViews.PromoCheckView;
import com.example.checkout.application.PromoCheckService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Whether a promo code applies to a cart. A missing {@code code} parameter reaches the service as an empty code.
 */
@RestController
@RequestMapping("/api/carts/{cartId}/promo-check")
class PromoCheckController {

    private final PromoCheckService checks;

    PromoCheckController(PromoCheckService checks) {
        this.checks = checks;
    }

    @GetMapping
    PromoCheckView check(@PathVariable String cartId, @RequestParam(defaultValue = "") String code) {
        return PromoViews.promoCheck(checks.check(cartId, code));
    }
}
