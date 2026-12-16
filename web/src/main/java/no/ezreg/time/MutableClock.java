package no.ezreg.time;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * Ei klokke som kan spolast fram. Blir berre brukt i dev og testar (ezreg.clock.mutable=true),
 * slik at simulatoren og testane kan "hoppe" 15 minutt fram utan å vente.
 */
public class MutableClock extends Clock {

    private final Clock base;
    private volatile Duration offset = Duration.ZERO;

    public MutableClock(Clock base) {
        this.base = base;
    }

    @Override public ZoneId getZone() { return base.getZone(); }
    @Override public Clock withZone(ZoneId zone) { return this; }
    @Override public Instant instant() { return base.instant().plus(offset); }

    public void advance(Duration d) { offset = offset.plus(d); }
    public void reset() { offset = Duration.ZERO; }
    public Duration getOffset() { return offset; }
}
