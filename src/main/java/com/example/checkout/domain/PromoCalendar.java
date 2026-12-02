package com.example.checkout.domain;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The dates of promo codes are calendar dates in Moscow, whatever zone the clock of the service keeps.
 */
public final class PromoCalendar {

    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");

    private PromoCalendar() {
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.ofInstant(clock.instant(), MOSCOW);
    }
}
