package pl.vistula.marketplace.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pl.vistula.marketplace.product.ProductDtos.ProductRequest;
import pl.vistula.marketplace.product.ProductDtos.ProductResponse;
import pl.vistula.marketplace.product.ProductService;

import java.net.URI;
import java.util.List;

/**
 * CRUD for OUR products. GET /api/products is also the endpoint the PARTNER calls (API-CONTRACT.md),
 * so it returns only our own products from our own database, never the partner's.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    // GET /api/products  or  GET /api/products?category=Books
    @GetMapping
    public List<ProductResponse> list(@RequestParam(required = false) String category) {
        return service.list(category);
    }

    // GET /api/products/1
    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable long id) {
        return service.get(id);
    }

    // POST /api/products  -> 201 Created + Location: /api/products/{id}
    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    // PUT /api/products/1  (replaces all fields)
    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable long id, @Valid @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    // DELETE /api/products/1  -> 204 No Content
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
