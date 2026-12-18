package no.ezreg.admin;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import no.ezreg.dashboard.DashboardService;
import no.ezreg.receiver.Receiver;
import no.ezreg.receiver.ReceiverRepository;
import no.ezreg.receiver.ReceiverService;
import no.ezreg.site.WorksiteRepository;
import no.ezreg.user.AppUserRepository;
import no.ezreg.user.Role;
import no.ezreg.visit.VisitRepository;
import no.ezreg.web.Csv;
import no.ezreg.web.Fmt;
import no.ezreg.worker.BeaconAssignment;
import no.ezreg.worker.BeaconAssignmentRepository;
import no.ezreg.worker.BeaconRepository;
import no.ezreg.worker.Worker;
import no.ezreg.worker.WorkerRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Admin-sidene. Heile /admin/** krev rolla ADMIN (sjå SecurityConfig). */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final AdminService admin;
    private final ReceiverService receiverService;
    private final DashboardService dashboard;
    private final WorksiteRepository worksites;
    private final AppUserRepository users;
    private final WorkerRepository workers;
    private final BeaconRepository beacons;
    private final BeaconAssignmentRepository assignments;
    private final ReceiverRepository receivers;
    private final VisitRepository visits;
    private final Fmt fmt;

    public AdminController(AdminService admin, ReceiverService receiverService, DashboardService dashboard,
                           WorksiteRepository worksites, AppUserRepository users, WorkerRepository workers,
                           BeaconRepository beacons, BeaconAssignmentRepository assignments,
                           ReceiverRepository receivers, VisitRepository visits, Fmt fmt) {
        this.admin = admin;
        this.receiverService = receiverService;
        this.dashboard = dashboard;
        this.worksites = worksites;
        this.users = users;
        this.workers = workers;
        this.beacons = beacons;
        this.assignments = assignments;
        this.receivers = receivers;
        this.visits = visits;
        this.fmt = fmt;
    }

    @GetMapping
    public String index() {
        return "redirect:/admin/worksites";
    }

    // ---------- Arbeidsplassar ----------

    @GetMapping("/worksites")
    public String worksites(Model model) {
        model.addAttribute("worksites", worksites.findAllByOrderByActiveDescNameAsc());
        model.addAttribute("foremen", users.findAll().stream().filter(u -> u.getRole() == Role.FOREMAN).toList());
        return "admin/worksites";
    }

    @PostMapping("/worksites")
    public String createWorksite(@RequestParam String name, @RequestParam(required = false) String address,
                                 RedirectAttributes ra) {
        return run(ra, () -> admin.createWorksite(name, address), "Arbeidsplassen er oppretta.", "/admin/worksites");
    }

    @PostMapping("/worksites/{id}/end")
    public String endWorksite(@PathVariable Long id, RedirectAttributes ra) {
        return run(ra, () -> { admin.endWorksite(id); return null; },
                "Arbeidsplassen er avslutta. Data blir sletta når oppbevaringstida er ute.", "/admin/worksites");
    }

    @PostMapping("/worksites/{id}/reopen")
    public String reopenWorksite(@PathVariable Long id, RedirectAttributes ra) {
        return run(ra, () -> { admin.reopenWorksite(id); return null; }, "Arbeidsplassen er aktiv att.", "/admin/worksites");
    }

    @PostMapping("/worksites/{id}/foremen")
    public String addForeman(@PathVariable Long id, @RequestParam Long userId, RedirectAttributes ra) {
        return run(ra, () -> { admin.addForeman(id, userId); return null; }, "Formannen er lagd til.", "/admin/worksites");
    }

    @PostMapping("/worksites/{id}/foremen/{userId}/remove")
    public String removeForeman(@PathVariable Long id, @PathVariable Long userId, RedirectAttributes ra) {
        return run(ra, () -> { admin.removeForeman(id, userId); return null; }, "Formannen er fjerna.", "/admin/worksites");
    }

    // ---------- Formenn ----------

    @GetMapping("/users")
    public String users(Model model) {
        model.addAttribute("users", users.findAll());
        return "admin/users";
    }

    @PostMapping("/users")
    public String createUser(@RequestParam String username, @RequestParam String displayName,
                             @RequestParam String password, RedirectAttributes ra) {
        return run(ra, () -> admin.createForeman(username, displayName, password), "Formannen er oppretta.", "/admin/users");
    }

    // ---------- Arbeidarar ----------

    @GetMapping("/workers")
    public String workers(Model model) {
        Map<Long, List<Integer>> beaconsByWorker = assignments.findByValidToIsNull().stream()
                .collect(Collectors.groupingBy(a -> a.getWorker().getId(),
                        Collectors.mapping(a -> a.getBeacon().getMinor(), Collectors.toList())));
        model.addAttribute("workers", workers.findAllByOrderByNameAsc());
        model.addAttribute("beaconsByWorker", beaconsByWorker);
        return "admin/workers";
    }

    @PostMapping("/workers")
    public String createWorker(@RequestParam String name, @RequestParam(required = false) String company,
                               @RequestParam(required = false) String phone, RedirectAttributes ra) {
        return run(ra, () -> admin.createWorker(name, company, phone), "Arbeidaren er lagd til.", "/admin/workers");
    }

    /** Innsyn (GDPR art. 15): alt vi har lagra om éin arbeidar. */
    @GetMapping("/workers/{id}/export.csv")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportWorker(@PathVariable Long id) {
        Worker w = workers.findById(id).orElseThrow();
        List<List<String>> rows = new java.util.ArrayList<>();
        rows.add(List.of("Arbeidar", w.getName(), nz(w.getCompany()), nz(w.getPhone()), "Oppretta " + fmt.dateTime(w.getCreatedAt())));
        for (BeaconAssignment a : assignments.findByWorkerIdOrderByValidFromDesc(id)) {
            rows.add(List.of("Beacon", "Minor " + a.getBeacon().getMinor(), "frå " + fmt.dateTime(a.getValidFrom()),
                    a.getValidTo() == null ? "har han no" : "til " + fmt.dateTime(a.getValidTo()), ""));
        }
        visits.findByWorkerIdOrderByArrivedAtDesc(id).forEach(v -> rows.add(List.of("Registrering",
                v.getWorksite().getName(), "kom " + fmt.dateTime(v.getArrivedAt()),
                v.getLeftAt() == null ? "på plass" : "dro " + fmt.dateTime(v.getLeftAt()),
                fmt.duration(v.getArrivedAt(), v.getLeftAt()))));
        return Csv.response("ezreg-innsyn-" + id + ".csv", List.of("Type", "Kva", "Frå", "Til", "Meir"), rows);
    }

    // ---------- Beaconar ----------

    @GetMapping("/beacons")
    public String beacons(Model model) {
        Map<Long, Worker> owner = assignments.findByValidToIsNull().stream()
                .collect(Collectors.toMap(a -> a.getBeacon().getId(), BeaconAssignment::getWorker));
        model.addAttribute("beacons", beacons.findAllByOrderByMinorAsc());
        model.addAttribute("owner", owner);
        model.addAttribute("workers", workers.findAllByOrderByNameAsc());
        return "admin/beacons";
    }

    @PostMapping("/beacons")
    public String createBeacon(@RequestParam int major, @RequestParam int minor,
                               @RequestParam(required = false) String label, RedirectAttributes ra) {
        return run(ra, () -> admin.createBeacon(major, minor, label), "Beaconen er registrert.", "/admin/beacons");
    }

    @PostMapping("/beacons/{id}/assign")
    public String assignBeacon(@PathVariable Long id, @RequestParam(required = false) Long workerId,
                               RedirectAttributes ra) {
        return run(ra, () -> { admin.assignBeacon(id, workerId); return null; },
                workerId == null ? "Beaconen er ikkje lenger delt ut." : "Beaconen er delt ut.", "/admin/beacons");
    }

    // ---------- Mottakarar ----------

    @GetMapping("/receivers")
    public String receivers(Model model) {
        List<Receiver> list = receivers.findAllSorted();
        var now = fmt.now();
        model.addAttribute("receivers", list);
        model.addAttribute("online", list.stream().collect(Collectors.toMap(Receiver::getId, r -> dashboard.isOnline(r, now))));
        model.addAttribute("worksites", worksites.findByActiveTrueOrderByName());
        return "admin/receivers";
    }

    @PostMapping("/receivers")
    public String createReceiver(@RequestParam Long worksiteId, @RequestParam String name, RedirectAttributes ra) {
        try{
        if (name.isBlank()) {
            ra.addFlashAttribute("error", "Mottakaren må ha eit namn.");
            return "redirect:/admin/receivers";
        }
        var created = receiverService.create(worksiteId, name.trim());
        ra.addFlashAttribute("newKey", created.key());
        ra.addFlashAttribute("newKeyFor", created.receiver().getName());
        } catch (IllegalArgumentException e){
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/receivers";
    }

    @PostMapping("/receivers/{id}/key")
    public String rotateKey(@PathVariable Long id, RedirectAttributes ra) {
        try {
        ra.addFlashAttribute("newKey", receiverService.rotateKey(id));
        ra.addFlashAttribute("newKeyFor", receivers.findById(id).orElseThrow().getName());
        } catch (IllegalArgumentException e){
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/receivers";
    }

    @PostMapping("/receivers/{id}/enabled")
    public String setEnabled(@PathVariable Long id, @RequestParam boolean enabled, RedirectAttributes ra) {
        run(ra, () -> {receiverService.setEnabled(id, enabled); return null;},
            enabled ? "Mottakaren er slått på." : "Mottakaren er sperra.", "/admin/receivers");
        return "redirect:/admin/receivers";
    }

    @PostMapping("/receivers/{id}/min-rssi")
    public String setMinRssi(@PathVariable Long id, @RequestParam int minRssi, RedirectAttributes ra) {
        run(ra, () -> {receiverService.setMinRssi(id, minRssi); return null;
        }, "Minste signalstyrke er lagra.", "/admin/receivers");
        receiverService.setMinRssi(id, minRssi);
        ra.addFlashAttribute("message", "Minste signalstyrke er lagra.");
        return "redirect:/admin/receivers";
    }

    private static String run(RedirectAttributes ra, Supplier<?> action, String ok, String target) {
        try {
            action.get();
            ra.addFlashAttribute("message", ok);
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + target;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
