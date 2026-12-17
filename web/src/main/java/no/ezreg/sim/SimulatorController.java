package no.ezreg.sim;

import java.time.Duration;
import no.ezreg.receiver.PowerSource;
import no.ezreg.receiver.ReceiverRepository;
import no.ezreg.worker.BeaconAssignment;
import no.ezreg.worker.BeaconAssignmentRepository;
import no.ezreg.worker.BeaconRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.stream.Collectors;

/** Sida /dev/sim. Berre i dev-profilen og berre for admin. */
@Controller
@Profile("dev")
@RequestMapping("/dev/sim")
public class SimulatorController {

    private final SimulatorService sim;
    private final ReceiverRepository receivers;
    private final BeaconRepository beacons;
    private final BeaconAssignmentRepository assignments;

    public SimulatorController(SimulatorService sim, ReceiverRepository receivers, BeaconRepository beacons,
                               BeaconAssignmentRepository assignments) {
        this.sim = sim;
        this.receivers = receivers;
        this.beacons = beacons;
        this.assignments = assignments;
    }

    @GetMapping
    public String page(Model model) {
        Map<Long, String> owner = assignments.findByValidToIsNull().stream()
                .collect(Collectors.toMap(a -> a.getBeacon().getId(), a -> a.getWorker().getName()));
        model.addAttribute("receivers", receivers.findAllSorted());
        model.addAttribute("beacons", beacons.findAllByOrderByMinorAsc());
        model.addAttribute("owner", owner);
        model.addAttribute("sim", sim);
        model.addAttribute("offsetMin", sim.clockOffset().toMinutes());
        return "dev/sim";
    }

    @PostMapping("/{rid}/activate")
    public String activate(@PathVariable Long rid) {
        sim.activate(rid);
        sim.sendAll();
        return "redirect:/dev/sim";
    }

    @PostMapping("/{rid}/beacon/{minor}")
    public String toggleBeacon(@PathVariable Long rid, @PathVariable int minor) {
        sim.toggleBeacon(rid, minor);
        sim.sendAll();
        return "redirect:/dev/sim";
    }

    @PostMapping("/{rid}/beacon/{minor}/battery")
    public String beaconBattery(@PathVariable Long rid, @PathVariable int minor, @RequestParam int pct) {
        sim.setBeaconBattery(rid, minor, pct);
        sim.sendAll();
        return "redirect:/dev/sim";
    }

    @PostMapping("/{rid}/connected")
    public String toggleConnected(@PathVariable Long rid) {
        sim.toggleConnected(rid);
        return "redirect:/dev/sim";
    }

    @PostMapping("/{rid}/device")
    public String device(@PathVariable Long rid, @RequestParam PowerSource power, @RequestParam int batteryPct) {
        sim.setDevice(rid, power, batteryPct);
        sim.sendAll();
        return "redirect:/dev/sim";
    }

    @PostMapping("/send")
    public String send() {
        sim.sendAll();
        return "redirect:/dev/sim";
    }

    @PostMapping("/advance")
    public String advance(@RequestParam int minutes) {
        sim.advance(Duration.ofMinutes(minutes));
        return "redirect:/dev/sim";
    }

    @PostMapping("/reset-clock")
    public String resetClock() {
        sim.resetClock();
        return "redirect:/dev/sim";
    }
}
