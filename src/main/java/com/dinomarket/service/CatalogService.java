package com.dinomarket.service;

import com.dinomarket.exception.NotFoundException;
import com.dinomarket.model.Category;
import com.dinomarket.model.Product;
import com.dinomarket.repository.CategoryRepository;
import com.dinomarket.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Преглед на категории и производи. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CatalogService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    public List<Category> getRootCategories() {
        return categoryRepository.findByParentIsNullOrderByName();
    }

    public Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Категорија", id));
    }

    /** Производи во категоријата и во сите нејзини подкатегории (на сите нивоа). */
    public List<Product> getProductsInCategory(Category category) {
        return productRepository.findByCategoryInOrderByName(withDescendants(category));
    }

    public Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Производ", id));
    }

    public List<Product> search(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return productRepository.findByNameContainingIgnoreCaseOrderByName(text.trim());
    }

    public List<Product> getDiscountedProducts() {
        return productRepository.findTop6ByDiscountPercentGreaterThanOrderByDiscountPercentDesc(0);
    }

    /** Патека од коренот до категоријата, за „breadcrumbs“ (Почетна › Електроника › Лаптопи). */
    public List<Category> getPath(Category category) {
        List<Category> path = new ArrayList<>();
        for (Category c = category; c != null; c = c.getParent()) {
            path.add(0, c);
        }
        return path;
    }

    static List<Category> withDescendants(Category category) {
        List<Category> result = new ArrayList<>();
        collect(category, result);
        return result;
    }

    private static void collect(Category category, List<Category> result) {
        result.add(category);
        for (Category child : category.getChildren()) {
            collect(child, result);
        }
    }
}
