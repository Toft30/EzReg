package no.ezreg.worker;

import jakarta.persistence.*;
import java.time.Instant;

/** Kven som hadde ein beacon i ein periode. validTo == null betyr "har han no". */
@Entity
@Table(name = "beacon_assignment")
public class BeaconAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "beacon_id")
    private Beacon beacon;

    @ManyToOne(optional = false)
    @JoinColumn(name = "worker_id")
    private Worker worker;

    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;

    @Column(name = "valid_to")
    private Instant validTo;

    protected BeaconAssignment() {
    }

    public BeaconAssignment(Beacon beacon, Worker worker, Instant validFrom) {
        this.beacon = beacon;
        this.worker = worker;
        this.validFrom = validFrom;
    }

    public void end(Instant at) {
        validTo = at;
    }

    public Long getId() { return id; }
    public Beacon getBeacon() { return beacon; }
    public Worker getWorker() { return worker; }
    public Instant getValidFrom() { return validFrom; }
    public Instant getValidTo() { return validTo; }
}
