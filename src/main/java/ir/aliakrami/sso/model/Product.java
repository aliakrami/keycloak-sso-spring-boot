package ir.aliakrami.sso.model;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class Product {
    private String id;
    private String name;
    private String category;
    private BigDecimal price;
    private boolean active;
}
