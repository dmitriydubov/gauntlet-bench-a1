package com.example.checkout.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PromoCalendarTest {

    @ParameterizedTest
    @CsvSource({
        "2027-08-31T20:59:59Z, UTC, 2027-08-31",
        "2027-08-31T21:00:00Z, UTC, 2027-09-01",
        "2027-08-31T21:00:00Z, America/New_York, 2027-09-01",
        "2027-05-31T20:59:59Z, Asia/Tokyo, 2027-05-31"
    })
    void todayIsTheDateInMoscowWhateverTheZoneOfTheClock(String instant, String clockZone, String today) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneId.of(clockZone));
        assertEquals(LocalDate.parse(today), PromoCalendar.today(clock));
    }

    @ParameterizedTest
    @CsvSource({
        "2027-08-31T20:59:59.999Z, 2027-08-31",
        "2027-08-31T21:00:00Z, 2027-09-01",
        "2027-05-31T21:00:00Z, 2027-06-01"
    })
    void theDateOfAMomentIsItsDateInMoscow(String moment, String date) {
        assertEquals(LocalDate.parse(date), PromoCalendar.dateOf(Instant.parse(moment)));
    }
}
