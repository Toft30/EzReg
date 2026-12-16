package no.ezreg.site;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import no.ezreg.user.AppUser;

@Entity
@Table(name = "worksite")
public class Worksite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String address;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "worksite_foreman",
            joinColumns = @JoinColumn(name = "worksite_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<AppUser> foremen = new HashSet<>();

    protected Worksite() {
    }

    public Worksite(String name, String address) {
        this.name = name;
        this.address = address;
    }

    /** Avslutt prosjektet. Data blir sletta når oppbevaringstida etter endedAt er over. */
    public void end(Instant at) {
        active = false;
        endedAt = at;
    }

    public void reopen() {
        active = true;
        endedAt = null;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public boolean isActive() { return active; }
    public Instant getEndedAt() { return endedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Set<AppUser> getForemen() { return foremen; }
}
