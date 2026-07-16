package com.souqsayarat.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;

public final class MutableClock extends Clock {

    private Instant current;
    private final ZoneId zone;

    /**
     * Creates a mutable UTC clock at the supplied instant.
     *
     * @param initialInstant initial time returned by the clock
     */
    public MutableClock(Instant initialInstant) {
        this(initialInstant, ZoneOffset.UTC);
    }

    /**
     * Creates a mutable clock at the supplied instant and zone.
     *
     * @param initialInstant initial time returned by the clock
     * @param zone clock time zone
     */
    private MutableClock(Instant initialInstant, ZoneId zone) {
        this.current = Objects.requireNonNull(initialInstant, "initialInstant");
        this.zone = Objects.requireNonNull(zone, "zone");
    }

    /**
     * Moves this clock forward by a positive duration.
     *
     * @param duration amount of time to add
     */
    public void advance(Duration duration) {
        current = current.plus(duration);
    }

    /**
     * Returns the clock time zone.
     *
     * @return configured zone
     */
    @Override
    public ZoneId getZone() {
        return zone;
    }

    /**
     * Returns a mutable clock at the same instant using another zone.
     *
     * @param requestedZone desired time zone
     * @return clock with the requested zone
     */
    @Override
    public Clock withZone(ZoneId requestedZone) {
        return new MutableClock(current, requestedZone);
    }

    /**
     * Returns the clock's current instant.
     *
     * @return current test time
     */
    @Override
    public Instant instant() {
        return current;
    }
}
