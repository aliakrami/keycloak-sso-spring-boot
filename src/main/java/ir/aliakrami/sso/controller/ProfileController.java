package ir.aliakrami.sso.controller;

import ir.aliakrami.sso.model.UserProfile;
import ir.aliakrami.sso.security.CurrentUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.stream.Collectors;

/**
 * Profile endpoints — any valid JWT grants access (no specific role required).
 *
 * Shows how to extract user info from the JWT using @CurrentUser.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    /**
     * Returns the current user's profile extracted from the JWT claims.
     * Uses the @CurrentUser convenience annotation (resolves to the Jwt principal).
     */
    @GetMapping
    public ResponseEntity<UserProfile> getProfile(@CurrentUser Jwt jwt) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        UserProfile profile = UserProfile.builder()
                .subject(jwt.getSubject())
                .username(jwt.getClaimAsString("preferred_username"))
                .email(jwt.getClaimAsString("email"))
                .firstName(jwt.getClaimAsString("given_name"))
                .lastName(jwt.getClaimAsString("family_name"))
                .roles(
                    auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .filter(a -> a.startsWith("ROLE_"))
                        .map(a -> a.substring(5))   // strip "ROLE_" prefix
                        .collect(Collectors.toList())
                )
                .scopes(
                    auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .filter(a -> a.startsWith("SCOPE_"))
                        .map(a -> a.substring(6))
                        .collect(Collectors.toList())
                )
                .build();

        log.debug("Profile requested by user={}", profile.getUsername());
        return ResponseEntity.ok(profile);
    }

    /**
     * Returns the raw JWT claims — useful for debugging token contents.
     */
    @GetMapping("/token")
    public ResponseEntity<?> getTokenClaims(@CurrentUser Jwt jwt) {
        return ResponseEntity.ok(Map(
                "subject",    jwt.getSubject(),
                "issuer",     jwt.getIssuer().toString(),
                "issuedAt",   jwt.getIssuedAt(),
                "expiresAt",  jwt.getExpiresAt(),
                "claims",     jwt.getClaims()
        ));
    }

    private static java.util.Map<String, Object> Map(String k1, Object v1,
            String k2, Object v2, String k3, Object v3,
            String k4, Object v4, String k5, Object v5) {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put(k1, v1); m.put(k2, v2); m.put(k3, v3); m.put(k4, v4); m.put(k5, v5);
        return m;
    }
}
