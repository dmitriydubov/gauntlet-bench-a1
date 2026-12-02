package com.example.checkout.acceptance;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The clock of the application under test. A scenario sets it to a local time in Moscow; every scenario starts at
 * 2027-07-15 12:00 in Moscow. Like the clock of the service, it keeps UTC.
 */
final class StandClock extends Clock {

    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");
    private static final LocalDateTime START = LocalDateTime.parse("2027-07-15T12:00");

    private final AtomicReference<Instant> now = new AtomicReference<>(inMoscow(START));

    void setInMoscow(LocalDateTime time) {
        now.set(inMoscow(time));
    }

    void reset() {
        setInMoscow(START);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(now.get(), zone);
    }

    @Override
    public Instant instant() {
        return now.get();
    }

    private static Instant inMoscow(LocalDateTime time) {
        return time.atZone(MOSCOW).toInstant();
    }
}
