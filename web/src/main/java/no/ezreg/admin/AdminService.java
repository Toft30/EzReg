package no.ezreg.admin;

import java.time.Clock;
import no.ezreg.site.Worksite;
import no.ezreg.site.WorksiteRepository;
import no.ezreg.user.AppUser;
import no.ezreg.user.AppUserRepository;
import no.ezreg.user.Role;
import no.ezreg.worker.Beacon;
import no.ezreg.worker.BeaconAssignment;
import no.ezreg.worker.BeaconAssignmentRepository;
import no.ezreg.worker.BeaconRepository;
import no.ezreg.worker.Worker;
import no.ezreg.worker.WorkerRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Det admin kan endre. Feil blir kasta som IllegalArgumentException med ei melding til brukaren. */
@Service
@Transactional
public class AdminService {

    private final WorksiteRepository worksites;
    private final AppUserRepository users;
    private final WorkerRepository workers;
    private final BeaconRepository beacons;
    private final BeaconAssignmentRepository assignments;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public AdminService(WorksiteRepository worksites, AppUserRepository users, WorkerRepository workers,
                        BeaconRepository beacons, BeaconAssignmentRepository assignments,
                        PasswordEncoder encoder, Clock clock) {
        this.worksites = worksites;
        this.users = users;
        this.workers = workers;
        this.beacons = beacons;
        this.assignments = assignments;
        this.encoder = encoder;
        this.clock = clock;
    }

    public Worksite createWorksite(String name, String address) {
        require(!name.isBlank(), "Arbeidsplassen må ha eit namn.");
        return worksites.save(new Worksite(name.trim(), blankToNull(address)));
    }

    public void endWorksite(Long id) {
        worksites.findById(id).orElseThrow().end(clock.instant());
    }

    public void reopenWorksite(Long id) {
        worksites.findById(id).orElseThrow().reopen();
    }

    public void addForeman(Long worksiteId, Long userId) {
        AppUser u = users.findById(userId).orElseThrow();
        require(u.getRole() == Role.FOREMAN, "Berre formenn kan knytast til ein arbeidsplass.");
        worksites.findById(worksiteId).orElseThrow().getForemen().add(u);
    }

    public void removeForeman(Long worksiteId, Long userId) {
        worksites.findById(worksiteId).orElseThrow().getForemen().removeIf(u -> u.getId().equals(userId));
    }

    public AppUser createForeman(String username, String displayName, String password) {
        require(!username.isBlank() && !displayName.isBlank(), "Fyll ut brukarnamn og namn.");
        require(password.length() >= 8, "Passordet må ha minst 8 teikn.");
        require(users.findByUsername(username.trim()).isEmpty(), "Brukarnamnet finst alt.");
        return users.save(new AppUser(username.trim(), encoder.encode(password), displayName.trim(), Role.FOREMAN));
    }

    public Worker createWorker(String name, String company, String phone) {
        require(!name.isBlank(), "Arbeidaren må ha eit namn.");
        return workers.save(new Worker(name.trim(), blankToNull(company), blankToNull(phone)));
    }

    public Beacon createBeacon(int major, int minor, String label) {
        require(major >= 0 && major <= 65535 && minor >= 0 && minor <= 65535, "Major og Minor må vere 0–65535.");
        require(!beacons.existsByMinor(minor), "Det finst alt ein beacon med Minor " + minor + ".");
        return beacons.save(new Beacon(major, minor, blankToNull(label)));
    }

    /** Gi beaconen til ein arbeidar (eller ta han tilbake om workerId er null). Den gamle perioden blir avslutta. */
    public void assignBeacon(Long beaconId, Long workerId) {
        var now = clock.instant();
        assignments.findByBeaconIdAndValidToIsNull(beaconId).ifPresent(a -> a.end(now));
        assignments.flush();
        if (workerId != null) {
            assignments.save(new BeaconAssignment(beacons.findById(beaconId).orElseThrow(),
                    workers.findById(workerId).orElseThrow(), now));
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
