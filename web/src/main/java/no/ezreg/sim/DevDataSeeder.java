package no.ezreg.sim;

import no.ezreg.admin.AdminService;
import no.ezreg.receiver.ReceiverService;
import no.ezreg.site.Worksite;
import no.ezreg.site.WorksiteRepository;
import no.ezreg.user.AppUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fyller ein tom database med demodata, berre i dev:
 * to arbeidsplassar, to formenn (formann/formann123 og formann2/formann123), arbeidarar, beaconar og mottakarar.
 */
@Component
@Profile("dev")
@Order(10)
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final WorksiteRepository worksites;
    private final AdminService admin;
    private final ReceiverService receivers;

    public DevDataSeeder(WorksiteRepository worksites, AdminService admin, ReceiverService receivers) {
        this.worksites = worksites;
        this.admin = admin;
        this.receivers = receivers;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (worksites.count() > 0) {
            return;
        }
        AppUser f1 = admin.createForeman("formann", "Ola Formann", "formann123");
        AppUser f2 = admin.createForeman("formann2", "Siri Formann", "formann123");

        Worksite storgata = admin.createWorksite("Storgata 1 – nybygg", "Storgata 1, Bergen");
        Worksite fjord = admin.createWorksite("Fjordvegen 8 – tilbygg", "Fjordvegen 8, Voss");
        admin.addForeman(storgata.getId(), f1.getId());
        admin.addForeman(fjord.getId(), f2.getId());

        String[][] people = {
                {"Kari Nordmann", "Byggmester AS"}, {"Ola Hansen", "Byggmester AS"},
                {"Per Lysgaard", "Lys og Straum AS"}, {"Aisha Rahimi", "VVS-partner AS"}, {"Nils Murar", "Mur og Puss AS"}};
        for (int i = 0; i < people.length; i++) {
            var w = admin.createWorker(people[i][0], people[i][1], null);
            var b = admin.createBeacon(1, 1001 + i, "Klistremerke " + (i + 1));
            admin.assignBeacon(b.getId(), w.getId());
        }
        admin.createBeacon(1, 1099, "Reserve (ikkje delt ut)");

        receivers.create(storgata.getId(), "Brakkerigg");
        receivers.create(fjord.getId(), "Port");
        log.warn("Demodata laga: formann/formann123 (Storgata), formann2/formann123 (Fjordvegen). Berre for utvikling!");
    }
}
