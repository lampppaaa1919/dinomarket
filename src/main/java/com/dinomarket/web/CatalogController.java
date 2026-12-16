package com.dinomarket.web;

import com.dinomarket.model.Category;
import com.dinomarket.model.Product;
import com.dinomarket.service.CartService;
import com.dinomarket.service.CatalogService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Почетна страница, категории, производи и пребарување. */
@Controller
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("categories", catalogService.getRootCategories());
        model.addAttribute("discounted", catalogService.getDiscountedProducts());
        return "index";
    }

    @GetMapping("/categories/{id}")
    public String category(@PathVariable Long id, Model model) {
        Category category = catalogService.getCategory(id);
        model.addAttribute("category", category);
        model.addAttribute("path", catalogService.getPath(category));
        model.addAttribute("products", catalogService.getProductsInCategory(category));
        return "category";
    }

    @GetMapping("/products/{id}")
    public String product(@PathVariable Long id, Model model) {
        Product product = catalogService.getProduct(id);
        model.addAttribute("product", product);
        model.addAttribute("path", catalogService.getPath(product.getCategory()));
        model.addAttribute("maxQuantity", CartService.MAX_QUANTITY_PER_ITEM);
        return "product";
    }

    @GetMapping("/search")
    public String search(@RequestParam(name = "q", defaultValue = "") String query, Model model) {
        model.addAttribute("query", query);
        model.addAttribute("products", catalogService.search(query));
        return "search";
    }
}
