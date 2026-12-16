package no.ezreg.worker;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BeaconRepository extends JpaRepository<Beacon, Long> {
    Optional<Beacon> findByMinor(int minor);
    boolean existsByMinor(int minor);
    List<Beacon> findAllByOrderByMinorAsc();
}
