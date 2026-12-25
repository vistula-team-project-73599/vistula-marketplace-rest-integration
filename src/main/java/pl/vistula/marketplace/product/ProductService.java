package pl.vistula.marketplace.product;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.vistula.marketplace.product.ProductDtos.ProductRequest;
import pl.vistula.marketplace.product.ProductDtos.ProductResponse;

import java.util.List;

/** CRUD for our own products. Never touches the partner's data. */
@Service
public class ProductService {

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> list(String category) {
        List<Product> products = (category == null || category.isBlank())
                ? repository.findAllByOrderByIdAsc()
                : repository.findByCategoryIgnoreCaseOrderByIdAsc(category.trim());
        return products.stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse get(long id) {
        return ProductResponse.from(find(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        apply(product, request);
        return ProductResponse.from(repository.saveAndFlush(product));
    }

    @Transactional
    public ProductResponse update(long id, ProductRequest request) {
        Product product = find(id);
        apply(product, request);
        return ProductResponse.from(repository.saveAndFlush(product));
    }

    @Transactional
    public void delete(long id) {
        repository.delete(find(id));
    }

    private Product find(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Product " + id + " not found"));
    }

    private static void apply(Product product, ProductRequest request) {
        product.setName(request.name().trim());
        product.setDescription(request.description() == null || request.description().isBlank()
                ? null : request.description().trim());
        product.setPrice(request.price());
        product.setCategory(request.category().trim());
        product.setStock(request.stock());
    }
}
