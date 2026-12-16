package no.ezreg.web;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import no.ezreg.config.EzregProperties;
import org.springframework.stereotype.Component;

/** Formatering av tider for sidene. Blir brukt i Thymeleaf som ${@fmt.time(...)}. */
@Component("fmt")
public class Fmt {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final ZoneId zone;
    private final Clock clock;

    public Fmt(EzregProperties props, Clock clock) {
        this.zone = ZoneId.of(props.displayZone());
        this.clock = clock;
    }

    public String time(Instant i) { return i == null ? "–" : TIME.format(i.atZone(zone)); }
    public String date(Instant i) { return i == null ? "–" : DATE.format(i.atZone(zone)); }
    public String dateTime(Instant i) { return i == null ? "–" : DATE_TIME.format(i.atZone(zone)); }
    public String date(LocalDate d) { return d == null ? "–" : DATE.format(d); }

    /** Varigheit frå from til to (eller til no om to er tom), t.d. "2 t 15 min". */
    public String duration(Instant from, Instant to) {
        if (from == null) return "–";
        Duration d = Duration.between(from, to == null ? now() : to);
        if (d.isNegative()) d = Duration.ZERO;
        long h = d.toHours();
        long m = d.toMinutesPart();
        return h > 0 ? h + " t " + m + " min" : m + " min";
    }

    /** "for 3 min sidan" */
    public String ago(Instant i) {
        if (i == null) return "aldri";
        return "for " + duration(i, null) + " sidan";
    }

    public Instant now() { return clock.instant(); }
    public LocalDate today() { return LocalDate.ofInstant(clock.instant(), zone); }
    public ZoneId zone() { return zone; }
}
