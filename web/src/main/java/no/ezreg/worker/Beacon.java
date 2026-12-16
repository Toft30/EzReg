package no.ezreg.worker;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "beacon")
public class Beacon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int major;

    @Column(nullable = false, unique = true)
    private int minor;

    private String label;

    @Column(name = "battery_pct")
    private Integer batteryPct;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Beacon() {
    }

    public Beacon(int major, int minor, String label) {
        this.major = major;
        this.minor = minor;
        this.label = label;
    }

    public void recordSeen(Instant at, Integer battery) {
        if (lastSeenAt == null || at.isAfter(lastSeenAt)) {
            lastSeenAt = at;
        }
        if (battery != null) {
            batteryPct = battery;
        }
    }

    public Long getId() { return id; }
    public int getMajor() { return major; }
    public int getMinor() { return minor; }
    public String getLabel() { return label; }
    public Integer getBatteryPct() { return batteryPct; }
    public Instant getLastSeenAt() { return lastSeenAt; }
}
