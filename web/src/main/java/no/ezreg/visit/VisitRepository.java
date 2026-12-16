package no.ezreg.visit;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import no.ezreg.worker.Beacon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VisitRepository extends JpaRepository<Visit, Long> {

    @Query("select v from Visit v where v.worksite.id = :worksiteId and v.worker.id = :workerId and v.leftAt is null")
    Optional<Visit> findOpen(Long worksiteId, Long workerId);

    Optional<Visit> findFirstByWorksiteIdAndWorkerIdAndLeftAtIsNotNullOrderByLeftAtDesc(Long worksiteId, Long workerId);

    @Query("select v from Visit v where v.worksite.id = :worksiteId and v.leftAt is null order by v.arrivedAt")
    List<Visit> findOpenBySite(Long worksiteId);

    /** Besøk som overlappar perioden [from, to). */
    @Query("""
            select v from Visit v
            where v.worksite.id = :worksiteId and v.arrivedAt < :to and (v.leftAt is null or v.leftAt >= :from)
            order by v.arrivedAt desc""")
    List<Visit> findInPeriod(Long worksiteId, Instant from, Instant to);

    List<Visit> findByWorkerIdOrderByArrivedAtDesc(Long workerId);

    @Query("""
            select distinct v.beacon from Visit v
            where v.worksite.id = :worksiteId and v.beacon is not null and v.lastSeenAt >= :since""")
    List<Beacon> findBeaconsSeenAtSiteSince(Long worksiteId, Instant since);
}
