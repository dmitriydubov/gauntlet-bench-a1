package com.example.checkout.application;

import com.example.checkout.domain.Money;
import com.example.checkout.domain.MoneyText;
import com.example.checkout.domain.PromoCode;
import com.example.checkout.domain.PromoCodeFormat;
import com.example.checkout.domain.PromoType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Checks a request to create a promo code field by field, in the order of the fields of the request, and refuses it
 * with the name of the first invalid field.
 */
final class PromoCodeValidator {

    private static final Pattern DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");
    private static final int NOT_USED = 0;
    private static final String NO_MINIMUM = "0";

    private PromoCodeValidator() {
    }

    static PromoCode validate(PromoCodeDraft draft) {
        String code = code(draft.code());
        PromoType type = type(draft.type());
        BigDecimal value = type.value(draft.value().required("value"))
                .orElseThrow(() -> CheckoutException.invalid("value"));
        LocalDate validFrom = date(draft.validFrom(), "validFrom");
        LocalDate validTo = validTo(draft.validTo(), validFrom);
        int usageLimit = usageLimit(draft.usageLimit());
        Money minOrderAmount = minOrderAmount(draft.minOrderAmount());
        boolean active = draft.active().orElse("active", Boolean.TRUE);
        return new PromoCode(code, type, value, validFrom, validTo, usageLimit, NOT_USED, minOrderAmount, active);
    }

    private static String code(RequestField<String> field) {
        return PromoCodeFormat.wellFormed(field.required("code")).orElseThrow(() -> CheckoutException.invalid("code"));
    }

    private static PromoType type(RequestField<String> field) {
        String name = field.required("type");
        return Arrays.stream(PromoType.values()).filter(type -> type.name().equals(name)).findFirst()
                .orElseThrow(() -> CheckoutException.invalid("type"));
    }

    private static LocalDate date(RequestField<String> field, String name) {
        return Optional.of(field.required(name)).filter(DATE.asMatchPredicate()).flatMap(PromoCodeValidator::parseDate)
                .orElseThrow(() -> CheckoutException.invalid(name));
    }

    private static Optional<LocalDate> parseDate(String text) {
        try {
            return Optional.of(LocalDate.parse(text));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private static LocalDate validTo(RequestField<String> field, LocalDate validFrom) {
        LocalDate validTo = date(field, "validTo");
        if (validTo.isBefore(validFrom)) {
            throw CheckoutException.invalid("validTo");
        }
        return validTo;
    }

    private static int usageLimit(RequestField<Integer> field) {
        return Optional.of(field.required("usageLimit")).filter(limit -> limit > 0)
                .orElseThrow(() -> CheckoutException.invalid("usageLimit"));
    }

    private static Money minOrderAmount(RequestField<String> field) {
        return MoneyText.read(field.orElse("minOrderAmount", NO_MINIMUM)).filter(amount -> !amount.isNegative())
                .orElseThrow(() -> CheckoutException.invalid("minOrderAmount"));
    }
}
