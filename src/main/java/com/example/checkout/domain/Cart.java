package com.example.checkout.domain;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Корзина: строки в порядке первого добавления товара и закреплённый промокод. Корзину меняют несколько запросов
 * сразу, поэтому каждое чтение и изменение идёт под её замком, а изменение возвращает снимок, взятый под тем же
 * замком: суммы и промокод одного ответа относятся к одному составу корзины.
 */
public final class Cart {

    private final String id;
    private final Object lock = new Object();
    private final Map<String, CartLine> lines = new LinkedHashMap<>();
    private Optional<String> promoCode = Optional.empty();

    public Cart(String id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    public String id() {
        return id;
    }

    /**
     * Добавляет товар; тот же товар ещё раз увеличивает количество своей строки.
     *
     * @return снимок корзины сразу после добавления
     */
    public CartSnapshot add(Product product, int quantity) {
        synchronized (lock) {
            lines.merge(product.sku(), new CartLine(product, quantity),
                    (line, added) -> new CartLine(line.product(), line.quantity() + added.quantity()));
            return snapshot();
        }
    }

    /**
     * Закрепляет промокод вместо прежнего, если он применим к текущему составу корзины на эту дату; иначе корзина
     * не меняется. Код, закреплённый раньше, проверяется заново, как любой другой.
     *
     * @return снимок корзины после попытки и причина отказа, пустая при закреплении
     */
    public PromoCodePinning pinPromoCode(PromoCode promo, LocalDate today) {
        synchronized (lock) {
            Optional<PromoReason> refusal = PromoReason.first(promo, today, eligibleSubtotal());
            if (refusal.isEmpty()) {
                promoCode = Optional.of(promo.code());
            }
            return new PromoCodePinning(snapshot(), refusal);
        }
    }

    /**
     * Снимает закреплённый промокод, если он есть.
     *
     * @return снимок корзины без промокода
     */
    public CartSnapshot unpinPromoCode() {
        synchronized (lock) {
            promoCode = Optional.empty();
            return snapshot();
        }
    }

    public CartSnapshot snapshot() {
        synchronized (lock) {
            return new CartSnapshot(id, lines(), subtotal(), eligibleSubtotal(), promoCode);
        }
    }

    public List<CartLine> lines() {
        synchronized (lock) {
            return List.copyOf(lines.values());
        }
    }

    public boolean isEmpty() {
        synchronized (lock) {
            return lines.isEmpty();
        }
    }

    public Money subtotal() {
        return sumOf(line -> true);
    }

    /**
     * Сумма строк товаров без акции: скидка по промокоду считается только от неё.
     */
    public Money eligibleSubtotal() {
        return sumOf(line -> !line.product().promotional());
    }

    private Money sumOf(Predicate<CartLine> counted) {
        synchronized (lock) {
            return lines.values().stream().filter(counted).map(CartLine::total).reduce(Money.ZERO, Money::plus);
        }
    }
}
