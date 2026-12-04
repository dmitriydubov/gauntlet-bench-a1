package com.example.checkout.application;

import java.util.Optional;

/**
 * Ключи повтора запроса на оформление заказа: за каждым занятым ключом — оформление, которое его заняло.
 */
public interface IdempotencyKeyRepository {

    /**
     * Закрепляет свободный ключ за оформлением. Из нескольких одновременных закреплений одного ключа успешно ровно
     * одно.
     *
     * @return оформление, за которым ключ уже закреплён; пусто, если ключ закреплён за этим оформлением
     */
    Optional<OrderReservation> reserve(String key, OrderReservation reservation);

    /**
     * Освобождает ключ, если он закреплён за этим оформлением; ключ другого оформления не трогает.
     */
    void release(String key, OrderReservation reservation);
}
