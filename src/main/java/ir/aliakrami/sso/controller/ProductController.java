package ir.aliakrami.sso.controller;

import ir.aliakrami.sso.model.Product;
import ir.aliakrami.sso.security.CurrentUser;
import ir.aliakrami.sso.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Product endpoints demonstrating three levels of RBAC:
 *
 *   GET    /api/v1/products        → any authenticated user  (hasAnyRole)
 *   GET    /api/v1/products/{id}   → user, manager, or admin (hasAnyRole)
 *   POST   /api/v1/products        → manager or admin only   (@PreAuthorize)
 *   PUT    /api/v1/products/{id}   → manager or admin only   (@PreAuthorize)
 *   DELETE /api/v1/products/{id}   → admin only              (@PreAuthorize)
 *
 * @PreAuthorize is evaluated before the method body runs.
 * A 403 Forbidden is returned if the condition is not met.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /**
     * List all products — any authenticated user.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('user', 'manager', 'admin')")
    public ResponseEntity<List<Product>> listProducts(@CurrentUser Jwt jwt) {
        log.debug("List products requested by user={}",
                jwt.getClaimAsString("preferred_username"));
        return ResponseEntity.ok(productService.findAll());
    }

    /**
     * Get single product — any authenticated user.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('user', 'manager', 'admin')")
    public ResponseEntity<Product> getProduct(@PathVariable String id,
                                               @CurrentUser Jwt jwt) {
        return productService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Create product — manager or admin only.
     * Returns 403 if a plain 'user' calls this endpoint.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('manager', 'admin')")
    public ResponseEntity<Product> createProduct(
            @RequestBody Product product,
            @CurrentUser Jwt jwt) {
        log.info("Product created by user={}", jwt.getClaimAsString("preferred_username"));
        Product created = productService.save(product);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Update product — manager or admin only.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('manager', 'admin')")
    public ResponseEntity<Product> updateProduct(
            @PathVariable String id,
            @RequestBody Product product,
            @CurrentUser Jwt jwt) {
        log.info("Product {} updated by user={}", id,
                jwt.getClaimAsString("preferred_username"));
        return productService.update(id, product)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Delete product — admin only.
     * Returns 403 for manager and user roles.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    public ResponseEntity<Map<String, String>> deleteProduct(
            @PathVariable String id,
            @CurrentUser Jwt jwt) {
        log.warn("Product {} deleted by admin={}",
                id, jwt.getClaimAsString("preferred_username"));
        boolean deleted = productService.delete(id);
        if (!deleted) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(Map.of(
                "message", "Product deleted",
                "id", id
        ));
    }
}
