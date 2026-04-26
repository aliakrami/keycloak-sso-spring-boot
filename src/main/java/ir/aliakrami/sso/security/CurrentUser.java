package ir.aliakrami.sso.security;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import java.lang.annotation.*;

/**
 * Convenience annotation to inject the current Keycloak JWT into a controller method.
 *
 * Usage:
 *   public ResponseEntity<?> getProfile(@CurrentUser Jwt jwt) { ... }
 *
 * Equivalent to @AuthenticationPrincipal Jwt but more readable.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal
public @interface CurrentUser {
}
