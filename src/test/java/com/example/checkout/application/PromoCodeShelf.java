package com.example.checkout.application;

import com.example.checkout.domain.PromoCode;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

/**
 * Справочник промокодов для тестов: тест кладёт и убирает промокоды напрямую, в том числе с любым {@code usedCount},
 * а справочник считает попытки добавить промокод. Замена промокода атомарна, как в справочнике сервиса.
 */
final class PromoCodeShelf implements PromoCodeRepository {

    private final Map<String, PromoCode> promoCodes = new ConcurrentHashMap<>();
    private final AtomicInteger additions = new AtomicInteger();

    void put(PromoCode promoCode) {
        promoCodes.put(promoCode.code(), promoCode);
    }

    void remove(String code) {
        promoCodes.remove(code);
    }

    int additions() {
        return additions.get();
    }

    @Override
    public boolean add(PromoCode promoCode) {
        additions.incrementAndGet();
        return promoCodes.putIfAbsent(promoCode.code(), promoCode) == null;
    }

    @Override
    public Optional<PromoCode> find(String code) {
        return Optional.ofNullable(promoCodes.get(code));
    }

    @Override
    public Optional<PromoCode> update(String code, UnaryOperator<PromoCode> change) {
        return Optional.ofNullable(promoCodes.computeIfPresent(code, (found, promoCode) -> change.apply(promoCode)));
    }
}
