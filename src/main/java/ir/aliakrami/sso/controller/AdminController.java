package ir.aliakrami.sso.controller;

import ir.aliakrami.sso.security.CurrentUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Admin-only endpoints.
 * The class-level @PreAuthorize applies to ALL methods in this controller.
 * No method in this class is reachable by user or manager roles.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('admin')")
public class AdminController {

    /**
     * Returns a system dashboard — admin only.
     */
    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> dashboard(
            @CurrentUser Jwt jwt,
            Authentication auth) {

        List<String> authorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());

        log.info("Admin dashboard accessed by user={}",
                jwt.getClaimAsString("preferred_username"));

        return ResponseEntity.ok(Map.of(
                "message",     "Welcome to the admin dashboard",
                "adminUser",   jwt.getClaimAsString("preferred_username"),
                "authorities", authorities,
                "tokenExpiry", jwt.getExpiresAt()
        ));
    }

    /**
     * Returns all JWT claims for inspection — admin only.
     * Useful for debugging Keycloak token contents in development.
     */
    @GetMapping("/token-inspect")
    public ResponseEntity<Map<String, Object>> inspectToken(@CurrentUser Jwt jwt) {
        return ResponseEntity.ok(Map.of(
                "subject",      jwt.getSubject(),
                "username",     jwt.getClaimAsString("preferred_username"),
                "email",        jwt.getClaimAsString("email"),
                "realmAccess",  jwt.getClaimAsMap("realm_access"),
                "clientAccess", jwt.getClaimAsMap("resource_access"),
                "scopes",       jwt.getClaimAsString("scope"),
                "issuer",       jwt.getIssuer().toString(),
                "issuedAt",     jwt.getIssuedAt(),
                "expiresAt",    jwt.getExpiresAt()
        ));
    }
}
