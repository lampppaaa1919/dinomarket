package com.dinomarket.web.api;

import com.dinomarket.model.Category;
import com.dinomarket.model.Product;
import com.dinomarket.service.CatalogService;
import com.dinomarket.service.PriceCalculator;
import com.dinomarket.web.api.dto.ApiDtos.CategoryDto;
import com.dinomarket.web.api.dto.ApiDtos.ProductDto;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API за каталогот.
 * <pre>
 * GET /api/categories                  - дрво на сите категории
 * GET /api/categories/{id}             - една категорија со подкатегориите
 * GET /api/categories/{id}/products    - производи во категоријата и подкатегориите
 * GET /api/products?search=текст       - пребарување по име
 * GET /api/products/{id}               - еден производ
 * </pre>
 */
@RestController
@RequestMapping("/api")
public class CatalogApiController {

    private final CatalogService catalogService;
    private final PriceCalculator priceCalculator;

    public CatalogApiController(CatalogService catalogService, PriceCalculator priceCalculator) {
        this.catalogService = catalogService;
        this.priceCalculator = priceCalculator;
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return catalogService.getRootCategories().stream().map(CategoryDto::from).toList();
    }

    @GetMapping("/categories/{id}")
    public CategoryDto category(@PathVariable Long id) {
        return CategoryDto.from(catalogService.getCategory(id));
    }

    @GetMapping("/categories/{id}/products")
    public List<ProductDto> productsInCategory(@PathVariable Long id) {
        Category category = catalogService.getCategory(id);
        return toDtos(catalogService.getProductsInCategory(category));
    }

    @GetMapping("/products")
    public List<ProductDto> search(@RequestParam(name = "search", defaultValue = "") String search) {
        return toDtos(catalogService.search(search));
    }

    @GetMapping("/products/{id}")
    public ProductDto product(@PathVariable Long id) {
        return toDto(catalogService.getProduct(id));
    }

    private List<ProductDto> toDtos(List<Product> products) {
        return products.stream().map(this::toDto).toList();
    }

    private ProductDto toDto(Product p) {
        return ProductDto.from(p, priceCalculator.discountedUnitPrice(p));
    }
}
