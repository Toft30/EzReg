package no.ezreg;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Kvar formann ser berre sin eigen arbeidsplass (PLAN.md punkt 3). */
class AccessTests extends IntegrationTest {

    @Autowired TestData data;

    TestData.Site a;
    TestData.Site b;

    @BeforeEach
    void setUp() {
        a = data.site("A");
        b = data.site("B");
        data.foreman("formannA", a.worksite());
        data.foreman("formannB", b.worksite());
    }

    String site(TestData.Site s) {
        return "/site/" + s.worksite().getId();
    }

    @Test
    void formannSerEigenArbeidsplass() throws Exception {
        mvc.perform(get(site(a)).with(user("formannA").roles("FOREMAN"))).andExpect(status().isOk());
        mvc.perform(get(site(a) + "/history").with(user("formannA").roles("FOREMAN"))).andExpect(status().isOk());
    }

    @Test
    void formannSerIkkjeAndreSinArbeidsplass() throws Exception {
        var foremanA = user("formannA").roles("FOREMAN");
        mvc.perform(get(site(b)).with(foremanA)).andExpect(status().isForbidden());
        mvc.perform(get(site(b) + "/now").with(foremanA)).andExpect(status().isForbidden());
        mvc.perform(get(site(b) + "/history").with(foremanA)).andExpect(status().isForbidden());
        mvc.perform(get(site(b) + "/history.csv?from=2026-01-01&to=2026-01-02").with(foremanA))
                .andExpect(status().isForbidden());
    }

    @Test
    void ikkjeEksisterandeArbeidsplassGirOgsaa403ForFormann() throws Exception {
        mvc.perform(get("/site/99999").with(user("formannA").roles("FOREMAN"))).andExpect(status().isForbidden());
    }

    @Test
    void formannMedEinPlassGaarRettTilOversikta() throws Exception {
        mvc.perform(get("/").with(user("formannA").roles("FOREMAN"))).andExpect(redirectedUrl(site(a)));
    }

    @Test
    void formannKjemIkkjeInnPaaAdminsider() throws Exception {
        mvc.perform(get("/admin/workers").with(user("formannA").roles("FOREMAN"))).andExpect(status().isForbidden());
    }

    @Test
    void adminSerAlt() throws Exception {
        var admin = user("admin").roles("ADMIN");
        mvc.perform(get(site(a)).with(admin)).andExpect(status().isOk());
        mvc.perform(get(site(b)).with(admin)).andExpect(status().isOk());
        for (String p : new String[]{"worksites", "users", "workers", "beacons", "receivers"}) {
            mvc.perform(get("/admin/" + p).with(admin)).andExpect(status().isOk());
        }
    }
}
