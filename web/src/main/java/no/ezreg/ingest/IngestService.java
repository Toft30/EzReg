package no.ezreg.ingest;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import no.ezreg.receiver.Receiver;
import no.ezreg.receiver.ReceiverRepository;
import no.ezreg.visit.VisitService;
import no.ezreg.worker.Beacon;
import no.ezreg.worker.BeaconAssignment;
import no.ezreg.worker.BeaconAssignmentRepository;
import no.ezreg.worker.BeaconRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IngestService {

    private final ReceiverRepository receivers;
    private final BeaconRepository beacons;
    private final BeaconAssignmentRepository assignments;
    private final VisitService visitService;
    private final Clock clock;

    public IngestService(ReceiverRepository receivers, BeaconRepository beacons,
                         BeaconAssignmentRepository assignments, VisitService visitService, Clock clock) {
        this.receivers = receivers;
        this.beacons = beacons;
        this.assignments = assignments;
        this.visitService = visitService;
        this.clock = clock;
    }

    @Transactional
    public IngestResponse ingest(Long receiverId, IngestRequest req) {
        Instant now = clock.instant();
        Receiver receiver = receivers.findById(receiverId).orElseThrow();

        // Same melding sendt to gonger (t.d. fordi svaret forsvann på mobilnettet): ignorer.
        if (Objects.equals(receiver.getLastSeq(), req.seq()) && receiver.getLastHeardAt() != null) {
            return new IngestResponse(now, 0, 0, true);
        }

        var d = req.device();
        receiver.recordContact(req.seq(), notInFuture(req.sentAt(), now),
                d == null ? null : d.batteryPct(), d == null ? null : d.batteryMv(),
                d == null ? null : d.power(), d == null ? null : d.rssiLte(), d == null ? null : d.fw());

        int accepted = 0;
        int ignored = 0;
        for (IngestRequest.Sighting s : req.sightingsOrEmpty()) {
            if (s.rssi() != null && s.rssi() < receiver.getMinRssi()) {
                ignored++; // for svakt signal, truleg nokon som går forbi
                continue;
            }
            Beacon beacon = beacons.findByMinor(s.minor()).orElse(null);
            if (beacon == null || beacon.getMajor() != s.major()) {
                ignored++; // ukjend beacon
                continue;
            }
            Instant lastSeen = notInFuture(s.lastSeen(), now);
            Instant firstSeen = notInFuture(s.firstSeen(), lastSeen);
            beacon.recordSeen(lastSeen, s.beaconBatteryPct());

            BeaconAssignment assignment = assignments.findByBeaconIdAndValidToIsNull(beacon.getId()).orElse(null);
            if (assignment == null) {
                ignored++; // beaconen er ikkje delt ut til nokon
                continue;
            }
            visitService.recordSighting(receiver.getWorksite(), assignment.getWorker(), beacon, firstSeen, lastSeen);
            accepted++;
        }

        visitService.closeDeparted(receiver.getWorksite().getId());
        return new IngestResponse(now, accepted, ignored, false);
    }

    private static Instant notInFuture(Instant t, Instant limit) {
        return t.isAfter(limit) ? limit : t;
    }
}
