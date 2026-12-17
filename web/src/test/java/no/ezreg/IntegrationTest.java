package no.ezreg;

import no.ezreg.time.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Felles oppsett for testar som brukar heile appen og ein ekte Postgres (Testcontainers).
 * Alle testklassane deler same Spring-kontekst og same database, som blir tømd før kvar test.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"ezreg.clock.mutable=true", "ezreg.departure-check-interval=1h"})
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected java.time.Clock clock;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE visit, receiver, beacon_assignment, beacon, worker, worksite_foreman, worksite, app_user RESTART IDENTITY CASCADE");
    }

    protected MutableClock mutableClock() {
        return (MutableClock) clock;
    }
}
