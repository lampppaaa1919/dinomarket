package com.dinomarket.repository;

import com.dinomarket.model.Category;
import com.dinomarket.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByCategoryInOrderByName(Collection<Category> categories);

    List<Product> findByNameContainingIgnoreCaseOrderByName(String text);

    List<Product> findTop6ByDiscountPercentGreaterThanOrderByDiscountPercentDesc(int discountPercent);

    boolean existsBySupplierSku(String supplierSku);
}
