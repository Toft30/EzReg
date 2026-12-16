package no.ezreg.config;

import java.time.Duration;
import java.time.Period;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Innstillingar under "ezreg." i application.properties. */
@ConfigurationProperties("ezreg")
public record EzregProperties(
        /** Kor lenge ein beacon kan vere borte før personen blir registrert som dratt. */
        @DefaultValue("15m") Duration leaveAfter,
        /** Kor lenge vi kan vente på ein mottakar før han blir rekna som fråkopla. */
        @DefaultValue("5m") Duration receiverOfflineAfter,
        /** Under denne grensa (prosent) blir det varsla om lite batteri. */
        @DefaultValue("20") int lowBatteryPct,
        /** Kor lenge data blir tekne vare på etter at ein arbeidsplass er avslutta. */
        @DefaultValue("P6M") Period retention,
        /** Tidssona tider blir viste i. */
        @DefaultValue("Europe/Oslo") String displayZone) {
}
