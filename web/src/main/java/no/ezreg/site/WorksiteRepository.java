package no.ezreg.site;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface WorksiteRepository extends JpaRepository<Worksite, Long> {

    @Query("select w from Worksite w join w.foremen f where f.username = :username order by w.name")
    List<Worksite> findForForeman(String username);

    @Query("select count(w) > 0 from Worksite w join w.foremen f where w.id = :id and f.username = :username")
    boolean foremanHasAccess(Long id, String username);

    List<Worksite> findByActiveTrueOrderByName();

    List<Worksite> findAllByOrderByActiveDescNameAsc();

    List<Worksite> findByActiveFalseAndEndedAtBefore(Instant cutoff);
}
