package ir.aliakrami.sso.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Converts a Keycloak JWT into a Spring Security Authentication object.
 *
 * Keycloak encodes realm roles inside the token at:
 *   token.realm_access.roles = ["admin", "manager", "user", ...]
 *
 * Spring Security's default converter does NOT read this claim — it only
 * reads the standard "scope" claim. This converter bridges that gap by:
 *
 *  1. Extracting realm roles from realm_access.roles
 *  2. Prefixing each with "ROLE_" to match Spring Security conventions
 *     e.g. "admin" → "ROLE_admin"
 *  3. Merging with any standard scope-based authorities
 *
 * After this conversion, @PreAuthorize("hasRole('admin')") works as expected.
 */
@Slf4j
@Component
public class KeycloakJwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtGrantedAuthoritiesConverter defaultConverter =
            new JwtGrantedAuthoritiesConverter();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        // Standard scope-based authorities (e.g. SCOPE_openid)
        Collection<GrantedAuthority> scopeAuthorities =
                defaultConverter.convert(jwt);

        // Keycloak realm roles → ROLE_xxx
        Collection<GrantedAuthority> realmRoles = extractRealmRoles(jwt);

        Collection<GrantedAuthority> allAuthorities = Stream.concat(
                scopeAuthorities != null ? scopeAuthorities.stream() : Stream.empty(),
                realmRoles.stream()
        ).collect(Collectors.toSet());

        String principalName = jwt.getClaimAsString("preferred_username");
        if (principalName == null) {
            principalName = jwt.getSubject();
        }

        log.debug("JWT authenticated: user={} authorities={}",
                principalName, allAuthorities);

        return new JwtAuthenticationToken(jwt, allAuthorities, principalName);
    }

    /**
     * Extracts realm-level roles from the Keycloak JWT structure:
     * {
     *   "realm_access": {
     *     "roles": ["admin", "manager", "offline_access", "uma_authorization"]
     *   }
     * }
     *
     * Keycloak internal roles (offline_access, uma_authorization, default-roles-*)
     * are filtered out — only application roles are mapped.
     */
    @SuppressWarnings("unchecked")
    private Collection<GrantedAuthority> extractRealmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !realmAccess.containsKey("roles")) {
            log.debug("No realm_access.roles claim found in JWT");
            return Collections.emptyList();
        }

        List<String> roles = (List<String>) realmAccess.get("roles");
        return roles.stream()
                .filter(role -> !isKeycloakInternalRole(role))
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .collect(Collectors.toList());
    }

    private boolean isKeycloakInternalRole(String role) {
        return role.equals("offline_access")
                || role.equals("uma_authorization")
                || role.startsWith("default-roles-");
    }
}
