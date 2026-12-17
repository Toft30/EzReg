package no.ezreg.retention;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import no.ezreg.config.EzregProperties;
import no.ezreg.site.Worksite;
import no.ezreg.site.WorksiteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Slettar arbeidsplassar (med mottakarar og alle registreringar) når oppbevaringstida etter
 * avslutta prosjekt er over. Standard: 6 månader (ezreg.retention=P6M). Køyrer kvar natt kl. 03.
 */
@Component
public class RetentionJob {

    private static final Logger log = LoggerFactory.getLogger(RetentionJob.class);

    private final WorksiteRepository worksites;
    private final EzregProperties props;
    private final Clock clock;

    public RetentionJob(WorksiteRepository worksites, EzregProperties props, Clock clock) {
        this.worksites = worksites;
        this.props = props;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "Europe/Oslo")
    @Transactional
    public int run() {
        ZoneId zone = ZoneId.of(props.displayZone());
        Instant cutoff = clock.instant().atZone(zone).minus(props.retention()).toInstant();
        int deleted = 0;
        for (Worksite w : worksites.findByActiveFalseAndEndedAtBefore(cutoff)) {
            log.info("Slettar arbeidsplass {} ({}), avslutta {}", w.getId(), w.getName(), w.getEndedAt());
            worksites.delete(w); // databasen slettar mottakarar og registreringar (ON DELETE CASCADE)
            deleted++;
        }
        return deleted;
    }
}
