package no.ezreg.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Lagar den første admin-brukaren når databasen ikkje har nokon admin.
 * Gjer ingenting om ezreg.bootstrap-admin.password ikkje er sett (slik er det i drift).
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public AdminBootstrap(AppUserRepository users, PasswordEncoder encoder,
                          @Value("${ezreg.bootstrap-admin.username:admin}") String username,
                          @Value("${ezreg.bootstrap-admin.password:}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.isBlank() || users.existsByRole(Role.ADMIN)) {
            return;
        }
        users.save(new AppUser(username, encoder.encode(password), "Administrator", Role.ADMIN));
        log.warn("Laga admin-brukaren '{}' frå ezreg.bootstrap-admin. Berre for utvikling!", username);
    }
}
