package com.example.checkout.application;

import com.example.checkout.domain.PromoCode;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Справочник промокодов по коду в верхнем регистре.
 */
public interface PromoCodeRepository {

    /**
     * Добавляет новый промокод; {@code false}, если промокод с этим кодом уже есть, и тогда справочник не меняется.
     * Из нескольких одновременных добавлений одного кода успешно ровно одно.
     */
    boolean add(PromoCode promoCode);

    Optional<PromoCode> find(String code);

    /**
     * Заменяет промокод с этим кодом результатом изменения. Замены одного кода идут по одной: изменение получает
     * последнюю версию промокода. Исключение изменения выходит наружу, и промокод остаётся прежним. Изменение не
     * обращается к справочнику: оно может выполняться под его замком.
     *
     * @return новая версия промокода; пусто, если промокода с этим кодом нет
     */
    Optional<PromoCode> update(String code, UnaryOperator<PromoCode> change);
}
