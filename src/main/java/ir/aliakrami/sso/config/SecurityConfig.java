package ir.aliakrami.sso.config;

import ir.aliakrami.sso.security.KeycloakJwtAuthConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security configuration for a stateless OAuth2 Resource Server.
 *
 * Key decisions:
 *  - STATELESS session — no HttpSession created, every request must carry a JWT
 *  - JWT validation via Keycloak's JWKS endpoint (configured in application.yml)
 *  - Role extraction delegated to KeycloakJwtAuthConverter (maps Keycloak realm
 *    roles to Spring Security GrantedAuthority objects)
 *  - @EnableMethodSecurity allows @PreAuthorize on individual controller methods
 *    for fine-grained RBAC beyond URL-level rules
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity          // enables @PreAuthorize, @PostAuthorize, @Secured
@RequiredArgsConstructor
public class SecurityConfig {

    private final KeycloakJwtAuthConverter keycloakJwtAuthConverter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // ── Stateless REST API — no sessions ───────────────────────────
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // ── CSRF disabled — not needed for stateless JWT APIs ──────────
            .csrf(csrf -> csrf.disable())

            // ── URL-level authorization rules ─────────────────────────────
            .authorizeHttpRequests(auth -> auth

                // Public endpoints — no token required
                .requestMatchers("/api/v1/public/**").permitAll()
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()

                // Any authenticated user (any valid JWT)
                .requestMatchers(HttpMethod.GET, "/api/v1/products/**").authenticated()

                // Fine-grained rules handled by @PreAuthorize on methods
                .requestMatchers("/api/v1/**").authenticated()

                // Everything else requires authentication
                .anyRequest().authenticated()
            )

            // ── OAuth2 Resource Server: validate JWT against Keycloak JWKS ─
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt
                    // Custom converter extracts Keycloak realm roles into
                    // Spring Security GrantedAuthority list
                    .jwtAuthenticationConverter(keycloakJwtAuthConverter)
                )
            );

        return http.build();
    }
}
