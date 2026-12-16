package no.ezreg.site;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Den einaste staden som avgjer om ein brukar får sjå ein arbeidsplass.
 * Admin ser alle. Ein formann ser berre arbeidsplassar han er knytt til.
 * Alle kontrollarar som tek imot ein worksiteId, skal gå gjennom require().
 */
@Service
public class WorksiteAccess {

    private final WorksiteRepository worksites;

    public WorksiteAccess(WorksiteRepository worksites) {
        this.worksites = worksites;
    }

    public Worksite require(Long worksiteId, Authentication auth) {
        if (!isAdmin(auth) && !worksites.foremanHasAccess(worksiteId, auth.getName())) {
            throw new AccessDeniedException("Ingen tilgang til arbeidsplass " + worksiteId);
        }
        return worksites.findById(worksiteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
