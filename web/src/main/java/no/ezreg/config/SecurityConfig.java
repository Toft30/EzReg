package no.ezreg.config;

import no.ezreg.ingest.ReceiverKeyFilter;
import no.ezreg.receiver.ReceiverRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

@Configuration
public class SecurityConfig {

    /**
     * Reglar for API-et som ESP32 brukar: nøkkel i Authorization-headeren, ingen økt, ingen CSRF.
     * Manglar eller feil nøkkel gir 401.
     */
    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http, ReceiverRepository receivers) throws Exception {
        http
            .securityMatcher("/api/**")
            .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("RECEIVER"))
            .addFilterBefore(new ReceiverKeyFilter(receivers), AnonymousAuthenticationFilter.class)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }

    /**
     * Reglar for nettsida: alt krev innlogging, bortsett frå innloggingssida, CSS og helsesjekk.
     * /admin og /dev (simulator) krev rolla ADMIN. Tilgang til kvar arbeidsplass blir sjekka i WorksiteAccess.
     */
    @Bean
    @Order(2)
    SecurityFilterChain webSecurity(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/js/**", "/actuator/health").permitAll()
                .requestMatchers("/admin/**", "/dev/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/", true).permitAll())
            .logout(Customizer.withDefaults());
        return http.build();
    }

    /** bcrypt som standard. Lagra hashar får prefikset {bcrypt}, så vi kan byte til argon2 seinare. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
