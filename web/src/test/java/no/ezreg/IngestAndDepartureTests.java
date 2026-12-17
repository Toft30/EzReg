package no.ezreg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import no.ezreg.visit.DepartureJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Testar meldingsformatet, "kom" og dro-regelen (PLAN.md punkt 1 og 5). */
class IngestAndDepartureTests extends IntegrationTest {

    @Autowired TestData data;
    @Autowired DepartureJob departureJob;

    TestData.Site site;

    @BeforeEach
    void setUp() {
        site = data.site("Storgata");
        data.workerWithBeacon("Kari", 1001);
    }

    long seq = 0;

    ResultActions send(String key, Integer... minors) throws Exception {
        Instant now = clock.instant();
        StringBuilder sightings = new StringBuilder();
        for (Integer m : minors) {
            if (!sightings.isEmpty()) sightings.append(',');
            sightings.append("""
                    {"major":1,"minor":%d,"rssi":-60,"firstSeen":"%s","lastSeen":"%s","beaconBatteryPct":80}"""
                    .formatted(m, now.minusSeconds(50), now));
        }
        String json = """
                {"seq":%d,"sentAt":"%s","device":{"batteryPct":90,"power":"MAINS"},"sightings":[%s]}"""
                .formatted(++seq, now, sightings);
        return mvc.perform(post("/api/v1/ingest")
                .header("Authorization", "Bearer " + key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    List<Map<String, Object>> visits() {
        return jdbc.queryForList("SELECT * FROM visit ORDER BY id");
    }

    void advance(int minutes) {
        mutableClock().advance(Duration.ofMinutes(minutes));
    }

    @Test
    void manglarEllerFeilNokkelGir401() throws Exception {
        send("ezr_feil", 1001).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/ingest").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sperraMottakarBlirAvvist() throws Exception {
        jdbc.update("UPDATE receiver SET enabled = false");
        send(site.receiverKey(), 1001).andExpect(status().isUnauthorized());
    }

    @Test
    void ugyldigMeldingGir400() throws Exception {
        mvc.perform(post("/api/v1/ingest").header("Authorization", "Bearer " + site.receiverKey())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sentAt\":\"tull\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void beaconSettGirKom() throws Exception {
        send(site.receiverKey(), 1001)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(1))
                .andExpect(jsonPath("$.serverTime").exists());
        assertThat(visits()).hasSize(1);
        assertThat(visits().getFirst().get("left_at")).isNull();
    }

    @Test
    void ukjendEllerIkkjeUtdeltBeaconBlirIgnorert() throws Exception {
        data.admin.createBeacon(1, 2000, null); // ikkje delt ut
        send(site.receiverKey(), 2000, 3000)
                .andExpect(jsonPath("$.accepted").value(0))
                .andExpect(jsonPath("$.ignored").value(2));
        assertThat(visits()).isEmpty();
    }

    @Test
    void ikkjeSettPaa15MinGirDroMedSistSettTidspunkt() throws Exception {
        send(site.receiverKey(), 1001);
        Instant lastSeen = clock.instant();
        advance(10);
        send(site.receiverKey()); // mottakaren lever, men ser ikkje beaconen
        assertThat(visits().getFirst().get("left_at")).isNull();
        advance(6);
        send(site.receiverKey());
        var v = visits().getFirst();
        assertThat(v.get("left_at")).isNotNull();
        assertThat(toInstant(v.get("left_at"))).isBetween(lastSeen.minusSeconds(1), lastSeen.plusSeconds(1));
    }

    @Test
    void turTilBilenUnder15MinHeld_besoketOpe() throws Exception {
        send(site.receiverKey(), 1001);
        advance(10);
        send(site.receiverKey());
        advance(2);
        send(site.receiverKey(), 1001);
        advance(20);
        send(site.receiverKey(), 1001);
        assertThat(visits()).hasSize(1);
        assertThat(visits().getFirst().get("left_at")).isNull();
    }

    @Test
    void fraakoplaMottakarGirIngenDro() throws Exception {
        send(site.receiverKey(), 1001);
        advance(60); // ingen meldingar i ein time
        departureJob.run();
        assertThat(visits().getFirst().get("left_at")).isNull();
    }

    @Test
    void naarMottakarenKjemTilbakeOgBeaconenErBorteBlirDroSettTilSistSett() throws Exception {
        send(site.receiverKey(), 1001);
        Instant lastSeen = clock.instant();
        advance(60);
        departureJob.run();
        send(site.receiverKey()); // tilbake, men Kari er ikkje der
        var v = visits().getFirst();
        assertThat(toInstant(v.get("left_at"))).isBetween(lastSeen.minusSeconds(1), lastSeen.plusSeconds(1));
    }

    @Test
    void kjemAttSeinareGirNyttBesok() throws Exception {
        send(site.receiverKey(), 1001);
        advance(16);
        send(site.receiverKey());
        advance(30);
        send(site.receiverKey(), 1001);
        assertThat(visits()).hasSize(2);
        assertThat(visits().get(1).get("left_at")).isNull();
    }

    @Test
    void sammeSeqToGongerBlirIgnorert() throws Exception {
        send(site.receiverKey(), 1001);
        seq--; // send same løpenummer på nytt
        send(site.receiverKey(), 1001).andExpect(jsonPath("$.duplicate").value(true));
    }

    @Test
    void forSvaktSignalBlirIgnorert() throws Exception {
        jdbc.update("UPDATE receiver SET min_rssi = -50"); // testmeldingane har rssi -60
        send(site.receiverKey(), 1001).andExpect(jsonPath("$.ignored").value(1));
        assertThat(visits()).isEmpty();
    }

    private static Instant toInstant(Object ts) {
        if (ts instanceof java.sql.Timestamp t) return t.toInstant();
        if (ts instanceof java.time.OffsetDateTime o) return o.toInstant();
        throw new IllegalArgumentException(String.valueOf(ts));
    }
}
