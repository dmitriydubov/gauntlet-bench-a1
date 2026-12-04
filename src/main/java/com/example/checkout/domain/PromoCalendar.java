package com.example.checkout.domain;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Календарь промокодов: даты действия промокода — календарные даты по Москве, в какой бы зоне ни шли часы сервиса.
 */
public final class PromoCalendar {

    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");

    private PromoCalendar() {
    }

    /**
     * Сегодняшняя дата по Москве по часам сервиса.
     */
    public static LocalDate today(Clock clock) {
        return dateOf(clock.instant());
    }

    /**
     * Дата по Москве в этот момент.
     */
    public static LocalDate dateOf(Instant moment) {
        return LocalDate.ofInstant(moment, MOSCOW);
    }
}
