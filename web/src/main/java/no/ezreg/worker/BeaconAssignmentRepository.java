package no.ezreg.worker;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BeaconAssignmentRepository extends JpaRepository<BeaconAssignment, Long> {
    Optional<BeaconAssignment> findByBeaconIdAndValidToIsNull(Long beaconId);
    List<BeaconAssignment> findByValidToIsNull();
    List<BeaconAssignment> findByWorkerIdOrderByValidFromDesc(Long workerId);
}
