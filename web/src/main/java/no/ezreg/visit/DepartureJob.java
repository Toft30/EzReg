package no.ezreg.visit;

import no.ezreg.site.Worksite;
import no.ezreg.site.WorksiteRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Køyrer dro-regelen for alle aktive arbeidsplassar kvart minutt. */
@Component
public class DepartureJob {

    private final WorksiteRepository worksites;
    private final VisitService visitService;

    public DepartureJob(WorksiteRepository worksites, VisitService visitService) {
        this.worksites = worksites;
        this.visitService = visitService;
    }

    @Scheduled(fixedDelayString = "${ezreg.departure-check-interval:60s}")
    public void run() {
        for (Worksite site : worksites.findByActiveTrueOrderByName()) {
            visitService.closeDeparted(site.getId());
        }
    }
}
