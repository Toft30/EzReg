package no.ezreg.receiver;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReceiverRepository extends JpaRepository<Receiver, Long> {

    Optional<Receiver> findByKeyHashAndEnabledTrue(String keyHash);

    List<Receiver> findByWorksiteIdOrderByNameAsc(Long worksiteId);

    @Query("select r from Receiver r order by r.worksite.name, r.name")
    List<Receiver> findAllSorted();

    /**
     * Det eldste "sist høyrt"-tidspunktet blant påslegne mottakarar på plassen.
     * Mottakarar som aldri har vore i kontakt, tel ikkje med.
     */
    @Query("""
            select min(r.lastHeardAt) from Receiver r
            where r.worksite.id = :worksiteId and r.enabled = true and r.lastHeardAt is not null""")
    Instant oldestLastHeard(Long worksiteId);
}
