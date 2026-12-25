package pl.vistula.marketplace.product;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    // select * from products order by id
    List<Product> findAllByOrderByIdAsc();

    // select * from products where lower(category) = lower(?) order by id
    List<Product> findByCategoryIgnoreCaseOrderByIdAsc(String category);
}
