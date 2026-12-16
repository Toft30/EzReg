package no.ezreg.worker;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "worker")
public class Worker {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String company;

    private String phone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Worker() {
    }

    public Worker(String name, String company, String phone) {
        this.name = name;
        this.company = company;
        this.phone = phone;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCompany() { return company; }
    public String getPhone() { return phone; }
    public Instant getCreatedAt() { return createdAt; }
}
