package no.ezreg.dashboard;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import no.ezreg.config.EzregProperties;
import no.ezreg.receiver.PowerSource;
import no.ezreg.receiver.Receiver;
import no.ezreg.receiver.ReceiverRepository;
import no.ezreg.visit.Visit;
import no.ezreg.visit.VisitRepository;
import no.ezreg.web.Fmt;
import no.ezreg.worker.Beacon;
import no.ezreg.worker.BeaconAssignment;
import no.ezreg.worker.BeaconAssignmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Det formannen ser: kven er her no, varsel og historikk. */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    public record PresentRow(String workerName, String company, Instant arrivedAt, Instant lastSeenAt) {}

    public record ReceiverRow(String name, boolean online, Instant lastHeardAt, Integer batteryPct, PowerSource power) {}

    public record HistoryRow(String workerName, String company, Instant arrivedAt, Instant leftAt) {}

    public record Overview(List<PresentRow> present, List<Alert> alerts, List<ReceiverRow> receivers) {}

    private final VisitRepository visits;
    private final ReceiverRepository receivers;
    private final BeaconAssignmentRepository assignments;
    private final EzregProperties props;
    private final Clock clock;
    private final Fmt fmt;

    public DashboardService(VisitRepository visits, ReceiverRepository receivers,
                            BeaconAssignmentRepository assignments, EzregProperties props, Clock clock, Fmt fmt) {
        this.visits = visits;
        this.receivers = receivers;
        this.assignments = assignments;
        this.props = props;
        this.clock = clock;
        this.fmt = fmt;
    }

    public Overview overview(Long worksiteId) {
        Instant now = clock.instant();

        List<PresentRow> present = visits.findOpenBySite(worksiteId).stream()
                .map(v -> new PresentRow(v.getWorker().getName(), v.getWorker().getCompany(),
                        v.getArrivedAt(), v.getLastSeenAt()))
                .toList();

        List<Alert> alerts = new ArrayList<>();
        List<ReceiverRow> receiverRows = new ArrayList<>();
        List<Receiver> siteReceivers = receivers.findByWorksiteIdOrderByNameAsc(worksiteId);
        if (siteReceivers.isEmpty()) {
            alerts.add(new Alert("warn", "Arbeidsplassen har ingen mottakar."));
        }
        for (Receiver r : siteReceivers) {
            boolean online = isOnline(r, now);
            receiverRows.add(new ReceiverRow(r.getName(), online, r.getLastHeardAt(), r.getBatteryPct(), r.getPower()));
            if (!r.isEnabled()) {
                continue;
            }
            if (r.getLastHeardAt() == null) {
                alerts.add(new Alert("warn", "Mottakar «" + r.getName() + "» har aldri vore i kontakt."));
                continue;
            }
            if (!online) {
                alerts.add(new Alert("error", "Mottakar «" + r.getName() + "» er fråkopla (sist høyrt "
                        + fmt.dateTime(r.getLastHeardAt()) + "). Ingen blir registrerte som dratt før han er tilbake."));
            }
            if (r.getPower() == PowerSource.BATTERY) {
                alerts.add(new Alert("warn", "Mottakar «" + r.getName() + "» går på batteri. Er straumen borte?"));
            }
            if (r.getBatteryPct() != null && r.getBatteryPct() < props.lowBatteryPct()) {
                alerts.add(new Alert("error", "Mottakar «" + r.getName() + "» har lite batteri ("
                        + r.getBatteryPct() + " %)."));
            }
        }

        Map<Long, String> beaconOwner = assignments.findByValidToIsNull().stream()
                .collect(Collectors.toMap(a -> a.getBeacon().getId(), a -> a.getWorker().getName()));
        for (Beacon b : visits.findBeaconsSeenAtSiteSince(worksiteId, now.minus(Duration.ofDays(14)))) {
            if (b.getBatteryPct() != null && b.getBatteryPct() < props.lowBatteryPct()) {
                alerts.add(new Alert("warn", "Beacon " + b.getMinor()
                        + (beaconOwner.containsKey(b.getId()) ? " (" + beaconOwner.get(b.getId()) + ")" : "")
                        + " har lite batteri (" + b.getBatteryPct() + " %). Byt batteri snart."));
            }
        }
        return new Overview(present, alerts, receiverRows);
    }

    public List<HistoryRow> history(Long worksiteId, Instant from, Instant to) {
        return visits.findInPeriod(worksiteId, from, to).stream()
                .map(DashboardService::historyRow)
                .toList();
    }

    public boolean isOnline(Receiver r, Instant now) {
        return r.isEnabled() && r.getLastHeardAt() != null
                && Duration.between(r.getLastHeardAt(), now).compareTo(props.receiverOfflineAfter()) <= 0;
    }

    private static HistoryRow historyRow(Visit v) {
        return new HistoryRow(v.getWorker().getName(), v.getWorker().getCompany(), v.getArrivedAt(), v.getLeftAt());
    }
}
