package no.ezreg.visit;

import jakarta.persistence.*;
import java.time.Instant;
import no.ezreg.site.Worksite;
import no.ezreg.worker.Beacon;
import no.ezreg.worker.Worker;

/** Éi registrering: arbeidaren kom (arrivedAt) og dro (leftAt). */
@Entity
@Table(name = "visit")
public class Visit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "worksite_id")
    private Worksite worksite;

    @ManyToOne(optional = false)
    @JoinColumn(name = "worker_id")
    private Worker worker;

    @ManyToOne
    @JoinColumn(name = "beacon_id")
    private Beacon beacon;

    @Column(name = "arrived_at", nullable = false)
    private Instant arrivedAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(name = "left_at")
    private Instant leftAt;

    protected Visit() {
    }

    public Visit(Worksite worksite, Worker worker, Beacon beacon, Instant arrivedAt, Instant lastSeenAt) {
        this.worksite = worksite;
        this.worker = worker;
        this.beacon = beacon;
        this.arrivedAt = arrivedAt;
        this.lastSeenAt = lastSeenAt.isBefore(arrivedAt) ? arrivedAt : lastSeenAt;
    }

    public void seen(Instant at) {
        if (at.isAfter(lastSeenAt)) {
            lastSeenAt = at;
        }
    }

    /** "Dro" blir sett til tidspunktet personen sist vart sett. */
    public void leave() {
        leftAt = lastSeenAt;
    }

    /** Brukt når seine (bufra) data viser at personen likevel ikkje hadde dratt. */
    public void reopen(Instant seenAt) {
        leftAt = null;
        seen(seenAt);
    }

    public boolean isOpen() { return leftAt == null; }
    public Long getId() { return id; }
    public Worksite getWorksite() { return worksite; }
    public Worker getWorker() { return worker; }
    public Beacon getBeacon() { return beacon; }
    public Instant getArrivedAt() { return arrivedAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public Instant getLeftAt() { return leftAt; }
}
