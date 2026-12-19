package no.ezreg.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import no.ezreg.site.Worksite;
import no.ezreg.site.WorksiteAccess;
import no.ezreg.web.Csv;
import no.ezreg.web.Fmt;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Sidene til formannen. Alle metodane sjekkar tilgang via WorksiteAccess.require(). */
@Controller
public class DashboardController {

    private final WorksiteAccess access;
    private final DashboardService dashboard;
    private final Fmt fmt;

    public DashboardController(WorksiteAccess access, DashboardService dashboard, Fmt fmt) {
        this.access = access;
        this.dashboard = dashboard;
        this.fmt = fmt;
    }

    @GetMapping("/site/{id}")
    public String site(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("site", access.require(id, auth));
        model.addAttribute("o", dashboard.overview(id));
        return "site";
    }

    /** Berre "på plass no"-delen. Sida hentar denne kvart 30. sekund. */
    @GetMapping("/site/{id}/now")
    public String now(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("site", access.require(id, auth));
        model.addAttribute("o", dashboard.overview(id));
        return "site :: now";
    }

    @GetMapping("/site/{id}/history")
    public String history(@PathVariable Long id, Authentication auth, Model model,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Worksite site = access.require(id, auth);
        Period p = period(from, to);
        model.addAttribute("site", site);
        model.addAttribute("from", p.from());
        model.addAttribute("to", p.to());
        model.addAttribute("rows", dashboard.history(id, start(p.from()), start(p.to().plusDays(1))));
        return "history";
    }

    @GetMapping("/site/{id}/history.csv")
    public ResponseEntity<byte[]> historyCsv(@PathVariable Long id, Authentication auth,
                                             @RequestParam (required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                             @RequestParam (required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        access.require(id, auth);
        Period p = period(from, to);
        List<List<String>> rows = dashboard.history(id, start(p.from()), start(p.to().plusDays(1))).stream()
                .map(r -> List.of(r.workerName(), nz(r.company()), fmt.dateTime(r.arrivedAt()),
                        r.leftAt() == null ? "på plass" : fmt.dateTime(r.leftAt()),
                        fmt.duration(r.arrivedAt(), r.leftAt())))
                .toList();
        return Csv.response("ezreg-" + p.from() + "-" + p.to() + ".csv",
                List.of("Namn", "Firma", "Kom", "Dro", "Varigheit"), rows);
    }

    private Instant start(LocalDate d) {
        return d.atStartOfDay(fmt.zone()).toInstant();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private record Period(LocalDate from, LocalDate to) {}
    
    private Period period(LocalDate from, LocalDate to){
        LocalDate f = from != null ? from : fmt.today();
        LocalDate t = to != null && !to.isBefore(f) ? to : f;
        return new Period(f, t);
    }
}
