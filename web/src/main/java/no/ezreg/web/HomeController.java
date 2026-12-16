package no.ezreg.web;

import java.util.List;
import no.ezreg.site.Worksite;
import no.ezreg.site.WorksiteAccess;
import no.ezreg.site.WorksiteRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final WorksiteRepository worksites;

    public HomeController(WorksiteRepository worksites) {
        this.worksites = worksites;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** Admin ser alle arbeidsplassar. Ein formann med berre éin plass går rett til oversikta. */
    @GetMapping("/")
    public String home(Authentication auth, Model model) {
        List<Worksite> sites = WorksiteAccess.isAdmin(auth)
                ? worksites.findAllByOrderByActiveDescNameAsc()
                : worksites.findForForeman(auth.getName());
        if (!WorksiteAccess.isAdmin(auth) && sites.size() == 1) {
            return "redirect:/site/" + sites.getFirst().getId();
        }
        model.addAttribute("sites", sites);
        return "index";
    }
}
