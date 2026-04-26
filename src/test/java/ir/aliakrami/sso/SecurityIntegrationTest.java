package ir.aliakrami.sso;

import ir.aliakrami.sso.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Security integration tests.
 *
 * Two approaches demonstrated:
 *  1. jwt() post-processor — builds a mock JWT with specific claims and authorities
 *     (preferred for OAuth2 resource server tests — most realistic)
 *  2. @WithMockUser — simpler, for basic role-based tests without JWT details
 *
 * Neither approach requires a running Keycloak instance.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    // Disable JWKS validation in tests — we supply mock JWTs directly
    "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=",
    "spring.security.oauth2.resourceserver.jwt.issuer-uri="
})
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductService productService;

    // ── Public endpoints ─────────────────────────────────────────────────────

    @Test
    void publicHealth_isAccessibleWithoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/public/health"))
                .andExpect(status().isOk());
    }

    @Test
    void publicInfo_isAccessibleWithoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/public/info"))
                .andExpect(status().isOk());
    }

    // ── Unauthenticated requests ──────────────────────────────────────────────

    @Test
    void products_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profile_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/profile"))
                .andExpect(status().isUnauthorized());
    }

    // ── User role ────────────────────────────────────────────────────────────

    @Test
    void products_withUserRole_canList() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                .with(jwt().authorities(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_user")
                )))
                .andExpect(status().isOk());
    }

    @Test
    void products_withUserRole_cannotCreate_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/products")
                .with(jwt().authorities(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_user")
                ))
                .contentType("application/json")
                .content("{\"name\":\"Test\",\"category\":\"Test\",\"price\":9.99,\"active\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void products_withUserRole_cannotDelete_returns403() throws Exception {
        mockMvc.perform(delete("/api/v1/products/p-001")
                .with(jwt().authorities(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_user")
                )))
                .andExpect(status().isForbidden());
    }

    // ── Manager role ─────────────────────────────────────────────────────────

    @Test
    void products_withManagerRole_canCreate() throws Exception {
        mockMvc.perform(post("/api/v1/products")
                .with(jwt().authorities(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_manager")
                ))
                .contentType("application/json")
                .content("{\"name\":\"New Book\",\"category\":\"Books\",\"price\":39.99,\"active\":true}"))
                .andExpect(status().isCreated());
    }

    @Test
    void products_withManagerRole_cannotDelete_returns403() throws Exception {
        mockMvc.perform(delete("/api/v1/products/p-001")
                .with(jwt().authorities(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_manager")
                )))
                .andExpect(status().isForbidden());
    }

    // ── Admin role ───────────────────────────────────────────────────────────

    @Test
    void products_withAdminRole_canDelete() throws Exception {
        mockMvc.perform(delete("/api/v1/products/p-002")
                .with(jwt().authorities(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_admin")
                )))
                .andExpect(status().isOk());
    }

    @Test
    void adminDashboard_withAdminRole_isAccessible() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard")
                .with(jwt()
                    .authorities(
                        new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_admin")
                    )
                    .jwt(j -> j.claim("preferred_username", "alice-admin")
                               .claim("email", "alice@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminUser").value("alice-admin"));
    }

    @Test
    void adminDashboard_withUserRole_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard")
                .with(jwt().authorities(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_user")
                )))
                .andExpect(status().isForbidden());
    }

    // ── Profile endpoint ─────────────────────────────────────────────────────

    @Test
    void profile_withValidJwt_returnsUserInfo() throws Exception {
        mockMvc.perform(get("/api/v1/profile")
                .with(jwt().jwt(j -> j
                    .subject("user-subject-123")
                    .claim("preferred_username", "bob-user")
                    .claim("email", "bob@example.com")
                    .claim("given_name", "Bob")
                    .claim("family_name", "Smith")
                )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("bob-user"))
                .andExpect(jsonPath("$.email").value("bob@example.com"));
    }
}
