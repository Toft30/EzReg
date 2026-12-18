package no.ezreg.sim;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedDeque;
import no.ezreg.ingest.IngestRequest;
import no.ezreg.receiver.PowerSource;
import no.ezreg.receiver.ReceiverService;
import no.ezreg.time.MutableClock;
import no.ezreg.visit.DepartureJob;
import no.ezreg.worker.Beacon;
import no.ezreg.worker.BeaconRepository;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Lèt som om han er ein eller fleire ESP32-ar. Sender ekte HTTP-kall til /api/v1/ingest
 * med nøkkelen til mottakaren, akkurat slik ein ekte ESP32 skal gjere.
 * Finst berre i dev-profilen.
 */
@Service
@Profile("dev")
public class SimulatorService {

    /** Tilstanden til éin simulert ESP32. */
    public static class SimReceiver {
        final Long receiverId;
        final String key;
        public boolean connected = true;
        public PowerSource power = PowerSource.MAINS;
        public int batteryPct = 95;
        public long seq = 0;
        /** Minor → batteri i prosent, for beaconar som er "i nærleiken". */
        public final Map<Integer, Integer> present = new LinkedHashMap<>();
        /** Batteri for beaconar som ikkje er her no, så verdien blir hugsa. */
        public final Map<Integer, Integer> battery = new LinkedHashMap<>();

        SimReceiver(Long receiverId, String key) {
            this.receiverId = receiverId;
            this.key = key;
        }

        public boolean isPresent(int minor) { return present.containsKey(minor); }
        public int batteryOf(int minor) { return battery.getOrDefault(minor, 90); }
    }

    private final Map<Long, SimReceiver> sims = new LinkedHashMap<>();
    private final Deque<String> log = new ConcurrentLinkedDeque<>();
    private final ReceiverService receiverService;
    private final BeaconRepository beacons;
    private final DepartureJob departureJob;
    private final RestClient http;
    private final Environment env;
    private final Clock clock;

    public SimulatorService(ReceiverService receiverService, BeaconRepository beacons, DepartureJob departureJob,
                            Environment env, Clock clock) {
        this.receiverService = receiverService;
        this.beacons = beacons;
        this.departureJob = departureJob;
        this.http = RestClient.create();
        this.env = env;
        this.clock = clock;
    }

    public synchronized SimReceiver get(Long receiverId) {
        return sims.get(receiverId);
    }

    /** Tek i bruk ein mottakar i simulatoren. Lagar ny nøkkel, så ein ekte ESP32 med same mottakar må få ny nøkkel etterpå. */
    public synchronized void activate(Long receiverId) {
        sims.put(receiverId, new SimReceiver(receiverId, receiverService.rotateKey(receiverId)));
        log("Mottakar " + receiverId + " er teken i bruk i simulatoren (ny nøkkel laga).");
    }

    public synchronized void toggleBeacon(Long receiverId, int minor) {
        SimReceiver s = sims.get(receiverId);
        if (s == null) return;
        if (s.present.remove(minor) == null) {
            s.present.put(minor, s.batteryOf(minor));
        }
    }

    public synchronized void setBeaconBattery(Long receiverId, int minor, int pct) {
        SimReceiver s = sims.get(receiverId);
        if (s == null) return;
        s.battery.put(minor, pct);
        s.present.computeIfPresent(minor, (k, v) -> pct);
    }

    public synchronized void toggleConnected(Long receiverId) {
        SimReceiver s = sims.get(receiverId);
        if (s == null) return;
        s.connected = !s.connected;
        log("Mottakar " + receiverId + (s.connected ? " er kopla til att." : " er kopla FRÅ (sender ingenting)."));
    }

    public synchronized void setDevice(Long receiverId, PowerSource power, int batteryPct) {
        SimReceiver s = sims.get(receiverId);
        if (s == null) return;
        s.power = power;
        s.batteryPct = batteryPct;
    }

    /** Køyrer av seg sjølv kvart minutt, som ein ekte ESP32. */
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public synchronized void tick() {
        if (!sims.isEmpty()) {
            sendAll();
        }
    }

    public synchronized void sendAll() {
        for (SimReceiver s : sims.values()) {
            if (s.connected) {
                send(s);
            }
        }
    }

    /**
     * Spolar klokka fram (berre i dev). Etterpå sender alle tilkopla mottakarar ei melding
     * og dro-regelen køyrer, slik at du ser resultatet med ein gong.
     */
    public synchronized void advance(Duration d) {
        if (!(clock instanceof MutableClock mc)) {
            log("Klokka kan ikkje spolast (ezreg.clock.mutable er ikkje true).");
            return;
        }
        mc.advance(d);
        log("Klokka er spola fram " + d.toMinutes() + " min.");
        sendAll();
        departureJob.run();
    }

    public synchronized void resetClock() {
        if (clock instanceof MutableClock mc) {
            mc.reset();
            log("Klokka er sett tilbake til verkeleg tid.");
        }
    }

    public Duration clockOffset() {
        return clock instanceof MutableClock mc ? mc.getOffset() : Duration.ZERO;
    }

    public List<String> log() {
        return new ArrayList<>(log);
    }

    private void send(SimReceiver s) {
        Instant now = clock.instant();
        List<IngestRequest.Sighting> sightings = new ArrayList<>();
        s.present.forEach((minor, battery) -> {
            int major = beacons.findByMinor(minor).map(Beacon::getMajor).orElse(1);
            sightings.add(new IngestRequest.Sighting(
                major, minor, -65, now.minusSeconds(55), now, battery));
        }); 
        var req = new IngestRequest(++s.seq, now,
                new IngestRequest.DeviceStatus(3300 + s.batteryPct * 9, s.batteryPct, s.power, -95, "sim-0.1"),
                sightings);
        String url = "http://localhost:" + env.getProperty("local.server.port", "8080") + "/api/v1/ingest";
        try {
            String body = http.post().uri(url)
                    .header("Authorization", "Bearer " + s.key)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(req)
                    .retrieve()
                    .body(String.class);
            log("→ mottakar " + s.receiverId + " seq " + s.seq + ", " + sightings.size() + " beacon(ar): " + body);
        } catch (Exception e) {
            log("✗ mottakar " + s.receiverId + ": " + e.getMessage());
        }
    }

    private void log(String line) {
        log.addFirst(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")
                .format(java.time.LocalTime.now()) + "  " + line);
        while (log.size() > 40) {
            log.removeLast();
        }
    }

    public synchronized Set<Long> activeIds() {
        return new LinkedHashSet<>(sims.keySet());
    }
}
