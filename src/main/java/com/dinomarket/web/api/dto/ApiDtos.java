package com.dinomarket.web.api.dto;

import com.dinomarket.model.Category;
import com.dinomarket.model.CustomerOrder;
import com.dinomarket.model.OrderLine;
import com.dinomarket.model.Product;
import com.dinomarket.service.LineCalculation;
import com.dinomarket.service.PriceSummary;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Објекти што REST API-то ги прима и враќа како JSON.
 * Ентитетите не се враќаат директно, за да не се открие внатрешната структура на базата.
 */
public final class ApiDtos {

    private ApiDtos() {
    }

    // ---------- Одговори ----------

    public record CategoryDto(Long id, String name, Long parentId, List<CategoryDto> children) {
        public static CategoryDto from(Category c) {
            return new CategoryDto(
                    c.getId(),
                    c.getName(),
                    c.getParent() == null ? null : c.getParent().getId(),
                    c.getChildren().stream().map(CategoryDto::from).toList());
        }
    }

    public record ProductDto(Long id,
                             String name,
                             String description,
                             String type,
                             BigDecimal price,
                             int discountPercent,
                             BigDecimal discountedPrice,
                             int vatPercent,
                             Integer stock,
                             boolean inStock,
                             Long categoryId,
                             String categoryName) {
        public static ProductDto from(Product p, BigDecimal discountedPrice) {
            return new ProductDto(
                    p.getId(),
                    p.getName(),
                    p.getDescription(),
                    p.getType().name(),
                    p.getPrice(),
                    p.getDiscountPercent(),
                    discountedPrice,
                    p.getVatRate().getPercent(),
                    p.isService() ? null : p.getStock(),
                    p.isInStock(),
                    p.getCategory() == null ? null : p.getCategory().getId(),
                    p.getCategory() == null ? null : p.getCategory().getName());
        }
    }

    public record CartItemDto(Long productId,
                              String name,
                              int quantity,
                              BigDecimal unitPrice,
                              BigDecimal discountedUnitPrice,
                              boolean bulkDiscount,
                              BigDecimal lineTotal) {
        public static CartItemDto from(LineCalculation l) {
            return new CartItemDto(l.product().getId(), l.product().getName(), l.quantity(),
                    l.unitPrice(), l.discountedUnitPrice(), l.bulkDiscount(), l.lineTotal());
        }
    }

    public record CartDto(List<CartItemDto> items,
                          int totalQuantity,
                          BigDecimal subtotal,
                          BigDecimal couponDiscount,
                          BigDecimal vat,
                          BigDecimal shipping,
                          BigDecimal total,
                          String coupon,
                          boolean couponRejected) {
        public static CartDto from(PriceSummary s) {
            List<CartItemDto> items = s.lines().stream().map(CartItemDto::from).toList();
            int totalQuantity = items.stream().mapToInt(CartItemDto::quantity).sum();
            return new CartDto(items, totalQuantity, s.subtotal(), s.couponDiscount(), s.vat(),
                    s.shipping(), s.total(), s.appliedCoupon(), s.couponRejected());
        }
    }

    public record OrderLineDto(String productName, int quantity, BigDecimal lineTotal) {
        public static OrderLineDto from(OrderLine l) {
            return new OrderLineDto(l.getProductName(), l.getQuantity(), l.getLineTotal());
        }
    }

    public record OrderDto(Long id,
                           LocalDateTime createdAt,
                           List<OrderLineDto> lines,
                           String coupon,
                           BigDecimal subtotal,
                           BigDecimal discount,
                           BigDecimal vat,
                           BigDecimal shipping,
                           BigDecimal total) {
        public static OrderDto from(CustomerOrder o) {
            return new OrderDto(o.getId(), o.getCreatedAt(),
                    o.getLines().stream().map(OrderLineDto::from).toList(),
                    o.getCouponCode(), o.getSubtotal(), o.getDiscount(), o.getVat(), o.getShipping(), o.getTotal());
        }
    }

    /** Резултат од увоз: увезени производи, и sku на прескокнатите и одбиените. */
    public record ImportResultDto(List<ProductDto> imported, List<String> skipped, List<String> rejected) {
    }

    /** Тело на одговор при грешка. */
    public record ApiError(int status, String error, String message, String path, LocalDateTime timestamp) {
    }

    // ---------- Барања ----------

    public record AddItemRequest(
            @NotNull(message = "productId е задолжително") Long productId,
            @NotNull(message = "quantity е задолжително")
            @Min(value = 1, message = "Количината мора да биде најмалку 1")
            @Max(value = 99, message = "Количината може да биде најмногу 99") Integer quantity) {
    }

    public record UpdateQuantityRequest(
            @NotNull(message = "quantity е задолжително")
            @Min(value = 0, message = "Количината не смее да биде негативна")
            @Max(value = 99, message = "Количината може да биде најмногу 99") Integer quantity) {
    }

    public record CouponRequest(@NotBlank(message = "Кодот на купонот е задолжителен") String code) {
    }
}
