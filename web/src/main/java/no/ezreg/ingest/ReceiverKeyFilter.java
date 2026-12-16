package no.ezreg.ingest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import no.ezreg.receiver.ReceiverKeys;
import no.ezreg.receiver.ReceiverRepository;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Les "Authorization: Bearer <nøkkel>", hashar nøkkelen og slår opp mottakaren.
 * Er ikkje dette ein @Component med vilje: han skal berre liggje i API-kjeda i SecurityConfig.
 */
public class ReceiverKeyFilter extends OncePerRequestFilter {

    private final ReceiverRepository receivers;

    public ReceiverKeyFilter(ReceiverRepository receivers) {
        this.receivers = receivers;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String key = header.substring("Bearer ".length()).trim();
            receivers.findByKeyHashAndEnabledTrue(ReceiverKeys.hash(key)).ifPresent(r -> {
                var auth = new UsernamePasswordAuthenticationToken(new ReceiverPrincipal(r.getId()), null,
                        List.of(new SimpleGrantedAuthority("ROLE_RECEIVER")));
                SecurityContext ctx = SecurityContextHolder.createEmptyContext();
                ctx.setAuthentication(auth);
                SecurityContextHolder.setContext(ctx);
            });
        }
        chain.doFilter(request, response);
    }
}
