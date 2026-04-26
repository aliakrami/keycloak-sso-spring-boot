package ir.aliakrami.sso.service;

import ir.aliakrami.sso.model.Product;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory product store for demonstration.
 * Replace with a Spring Data JPA repository for production use.
 */
@Service
public class ProductService {

    private final Map<String, Product> store = new ConcurrentHashMap<>();

    public ProductService() {
        // Seed with sample data
        save(Product.builder().id("p-001").name("Spring Boot in Action")
                .category("Books").price(new BigDecimal("49.99")).active(true).build());
        save(Product.builder().id("p-002").name("Kafka: The Definitive Guide")
                .category("Books").price(new BigDecimal("59.99")).active(true).build());
        save(Product.builder().id("p-003").name("Keycloak Identity and Access Management")
                .category("Books").price(new BigDecimal("54.99")).active(true).build());
        save(Product.builder().id("p-004").name("Kubernetes in Action")
                .category("Books").price(new BigDecimal("64.99")).active(false).build());
    }

    public List<Product> findAll() {
        return new ArrayList<>(store.values());
    }

    public Optional<Product> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    public Product save(Product product) {
        if (product.getId() == null) {
            product.setId("p-" + UUID.randomUUID().toString().substring(0, 8));
        }
        store.put(product.getId(), product);
        return product;
    }

    public Optional<Product> update(String id, Product updated) {
        if (!store.containsKey(id)) return Optional.empty();
        updated.setId(id);
        store.put(id, updated);
        return Optional.of(updated);
    }

    public boolean delete(String id) {
        return store.remove(id) != null;
    }
}
