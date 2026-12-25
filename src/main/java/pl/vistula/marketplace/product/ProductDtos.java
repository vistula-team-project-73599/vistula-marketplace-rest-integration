package pl.vistula.marketplace.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

/** JSON shapes of the products API. The response follows API-CONTRACT.md. */
public final class ProductDtos {

    /** All our prices are in Polish zloty. */
    public static final String CURRENCY = "PLN";

    private ProductDtos() {
    }

    /** Body of POST /api/products and PUT /api/products/{id}. */
    public record ProductRequest(
            @NotBlank(message = "Name is required")
            @Size(max = 100, message = "Name can have at most 100 characters")
            String name,

            @Size(max = 500, message = "Description can have at most 500 characters")
            String description,

            @NotNull(message = "Price is required")
            @DecimalMin(value = "0.00", message = "Price cannot be negative")
            @Digits(integer = 8, fraction = 2, message = "Price can have at most 2 decimal places")
            BigDecimal price,

            @NotBlank(message = "Category is required")
            @Size(max = 50, message = "Category can have at most 50 characters")
            String category,

            @NotNull(message = "Stock is required")
            @Min(value = 0, message = "Stock cannot be negative")
            Integer stock) {
    }

    /** One product as returned by GET /api/products (the shared contract) plus updatedAt. */
    public record ProductResponse(
            Long id,
            String name,
            String description,
            BigDecimal price,
            String currency,
            String category,
            int stock,
            Instant updatedAt) {

        public static ProductResponse from(Product p) {
            return new ProductResponse(p.getId(), p.getName(), p.getDescription(), p.getPrice(),
                    CURRENCY, p.getCategory(), p.getStock(), p.getUpdatedAt());
        }
    }
}
