package no.ezreg;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import no.ezreg.retention.RetentionJob;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Data blir sletta 6 månader etter at prosjektet er avslutta (PLAN.md punkt 7). */
class RetentionTests extends IntegrationTest {

    @Autowired TestData data;
    @Autowired RetentionJob retentionJob;

    @Test
    void sletterBerreArbeidsplassarAvsluttaForMeirEnn6MaanaderSidan() {
        var gammal = data.site("Gammal");
        var nyleg = data.site("Nyleg");
        var aktiv = data.site("Aktiv");
        Instant now = clock.instant();
        jdbc.update("UPDATE worksite SET active = false, ended_at = ? WHERE id = ?",
                java.sql.Timestamp.from(now.minus(200, ChronoUnit.DAYS)), gammal.worksite().getId());
        jdbc.update("UPDATE worksite SET active = false, ended_at = ? WHERE id = ?",
                java.sql.Timestamp.from(now.minus(30, ChronoUnit.DAYS)), nyleg.worksite().getId());

        assertThat(retentionJob.run()).isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT name FROM worksite ORDER BY name", String.class))
                .containsExactly("Aktiv", "Nyleg");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM receiver", Integer.class)).isEqualTo(2);
        assertThat(aktiv).isNotNull();
    }
}
