package no.ezreg.visit;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import no.ezreg.config.EzregProperties;
import no.ezreg.receiver.ReceiverRepository;
import no.ezreg.site.Worksite;
import no.ezreg.worker.Beacon;
import no.ezreg.worker.Worker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reglane for "kom" og "dro". */
@Service
public class VisitService {

    private final VisitRepository visits;
    private final ReceiverRepository receivers;
    private final Duration leaveAfter;

    public VisitService(VisitRepository visits, ReceiverRepository receivers, EzregProperties props) {
        this.visits = visits;
        this.receivers = receivers;
        this.leaveAfter = props.leaveAfter();
    }

    /**
     * Ein beacon er sett på plassen mellom firstSeen og lastSeen.
     * - Har arbeidaren eit ope besøk: oppdater "sist sett".
     * - Elles: lag eit nytt besøk ("kom"), eller opne det førre att om gapet var kortare enn 15 min
     *   (kan skje når bufra meldingar kjem seint).
     */
    @Transactional
    public void recordSighting(Worksite site, Worker worker, Beacon beacon, Instant firstSeen, Instant lastSeen) {
        Optional<Visit> open = visits.findOpen(site.getId(), worker.getId());
        if (open.isPresent()) {
            open.get().seen(lastSeen);
            return;
        }
        Optional<Visit> previous = visits
                .findFirstByWorksiteIdAndWorkerIdAndLeftAtIsNotNullOrderByLeftAtDesc(site.getId(), worker.getId());
        Instant arrivedAt = firstSeen;
        if (previous.isPresent()) {
            Visit prev = previous.get();
            if (!lastSeen.isAfter(prev.getLeftAt())) {
                return; // gamle data som alt er dekte av eit avslutta besøk
            }
            if (Duration.between(prev.getLastSeenAt(), firstSeen).compareTo(leaveAfter) < 0) {
                prev.reopen(lastSeen);
                return;
            }
            if (arrivedAt.isBefore(prev.getLeftAt())) {
                arrivedAt = prev.getLeftAt();
            }
        }
        visits.save(new Visit(site, worker, beacon, arrivedAt, lastSeen));
    }

    /**
     * Dro-regelen: eit besøk blir lukka når mottakarane på plassen har vore i live
     * minst 15 min etter at personen sist vart sett. "Dro" = sist sett.
     * Vi brukar den mottakaren som sist vart høyrd frå for lengst sidan. Er éin mottakar
     * fråkopla, blir altså ingen registrerte som dratt før han er tilbake.
     *
     * @return kor mange besøk som vart lukka
     */
    @Transactional
    public int closeDeparted(Long worksiteId) {
        Instant heard = receivers.oldestLastHeard(worksiteId);
        if (heard == null) {
            return 0;
        }
        int closed = 0;
        for (Visit v : visits.findOpenBySite(worksiteId)) {
            if (Duration.between(v.getLastSeenAt(), heard).compareTo(leaveAfter) >= 0) {
                v.leave();
                closed++;
            }
        }
        return closed;
    }
}
