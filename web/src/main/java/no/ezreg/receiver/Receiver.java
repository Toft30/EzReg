package no.ezreg.receiver;

import jakarta.persistence.*;
import java.time.Instant;
import no.ezreg.site.Worksite;

/** Ein ESP32 som står på ein arbeidsplass og lyttar etter beaconar. */
@Entity
@Table(name = "receiver")
public class Receiver {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "worksite_id")
    private Worksite worksite;

    @Column(nullable = false)
    private String name;

    @Column(name = "key_hash", unique = true)
    private String keyHash;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "min_rssi", nullable = false)
    private int minRssi = -100;

    /** Tidspunktet (frå ESP-en si klokke) i den nyaste meldinga vi har fått. */
    @Column(name = "last_heard_at")
    private Instant lastHeardAt;

    @Column(name = "last_seq")
    private Long lastSeq;

    @Column(name = "battery_pct")
    private Integer batteryPct;

    @Column(name = "battery_mv")
    private Integer batteryMv;

    @Enumerated(EnumType.STRING)
    private PowerSource power;

    @Column(name = "lte_rssi")
    private Integer lteRssi;

    private String firmware;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Receiver() {
    }

    public Receiver(Worksite worksite, String name) {
        this.worksite = worksite;
        this.name = name;
    }

    /** Oppdater status frå ei melding. lastHeardAt går aldri bakover (eldre, bufra meldingar kan kome seint). */
    public void recordContact(long seq, Instant sentAt, Integer batteryPct, Integer batteryMv,
                              PowerSource power, Integer lteRssi, String firmware) {
        this.lastSeq = seq;
        if (lastHeardAt == null || sentAt.isAfter(lastHeardAt)) {
            lastHeardAt = sentAt;
            if (batteryPct != null) this.batteryPct = batteryPct;
            if (batteryMv != null) this.batteryMv = batteryMv;
            if (power != null) this.power = power;
            if (lteRssi != null) this.lteRssi = lteRssi;
            if (firmware != null) this.firmware = firmware;
        }
    }

    public void setKeyHash(String keyHash) { this.keyHash = keyHash; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setMinRssi(int minRssi) { this.minRssi = minRssi; }

    public Long getId() { return id; }
    public Worksite getWorksite() { return worksite; }
    public String getName() { return name; }
    public boolean hasKey() { return keyHash != null; }
    public boolean isEnabled() { return enabled; }
    public int getMinRssi() { return minRssi; }
    public Instant getLastHeardAt() { return lastHeardAt; }
    public Long getLastSeq() { return lastSeq; }
    public Integer getBatteryPct() { return batteryPct; }
    public Integer getBatteryMv() { return batteryMv; }
    public PowerSource getPower() { return power; }
    public Integer getLteRssi() { return lteRssi; }
    public String getFirmware() { return firmware; }
}
