package ir.aliakrami.sso.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Public endpoints — no JWT required.
 * Demonstrates the permitAll() rule in SecurityConfig.
 */
@RestController
@RequestMapping("/api/v1/public")
public class PublicController {

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "message", "This endpoint is public — no token required"
        ));
    }

    @GetMapping("/info")
    public ResponseEntity<Map<String, String>> info() {
        return ResponseEntity.ok(Map.of(
                "service", "keycloak-sso-spring-boot",
                "description", "Spring Boot OAuth2 Resource Server with Keycloak",
                "auth", "Send requests with: Authorization: Bearer <token>"
        ));
    }
}
