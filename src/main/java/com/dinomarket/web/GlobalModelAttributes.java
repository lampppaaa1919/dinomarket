package com.dinomarket.web;

import com.dinomarket.model.Category;
import com.dinomarket.service.CatalogService;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

/**
 * Податоци потребни на секоја HTML страница (мени со категории, број на ставки во кошничката).
 * Важи само за UI контролерите, не и за REST API-то.
 */
@ControllerAdvice(assignableTypes = {CatalogController.class, CartController.class})
public class GlobalModelAttributes {

    private final CatalogService catalogService;

    public GlobalModelAttributes(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @ModelAttribute("menuCategories")
    public List<Category> menuCategories() {
        return catalogService.getRootCategories();
    }

    @ModelAttribute("cartCount")
    public int cartCount(HttpSession session) {
        return CartSession.get(session).getTotalQuantity();
    }
}
