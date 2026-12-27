package com.dinomarket.model;

import com.dinomarket.exception.InsufficientStockException;
import jakarta.persistence.*;

import java.math.BigDecimal;

/**
 * Производ или услуга во пазарот.
 * Цената е без ДДВ (нето); ДДВ се пресметува во {@link com.dinomarket.service.PriceCalculator}.
 */
@Entity
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    /** Нето цена по единица, во денари. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    /** Залиха. Се игнорира за услуги. */
    private int stock;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VatRate vatRate;

    /** Попуст на производот во проценти (0–90). */
    private int discountPercent;

    @ManyToOne(fetch = FetchType.LAZY)
    private Category category;

    /** Шифра кај добавувачот; null за сопствени производи. */
    @Column(unique = true)
    private String supplierSku;

    protected Product() {
    }

    public Product(String name, String description, BigDecimal price, int stock,
                   ProductType type, VatRate vatRate, int discountPercent, Category category) {
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("Цената не смее да биде негативна");
        }
        if (stock < 0) {
            throw new IllegalArgumentException("Залихата не смее да биде негативна");
        }
        if (discountPercent < 0 || discountPercent > 90) {
            throw new IllegalArgumentException("Попустот мора да биде помеѓу 0 и 90%");
        }
        this.name = name;
        this.description = description;
        this.price = price;
        this.stock = stock;
        this.type = type;
        this.vatRate = vatRate;
        this.discountPercent = discountPercent;
        this.category = category;
    }

    public boolean isService() {
        return type == ProductType.SERVICE;
    }

    /** Дали може да се нарача дадената количина. Услугите се секогаш достапни. */
    public boolean isAvailable(int quantity) {
        return isService() || stock >= quantity;
    }

    public boolean isInStock() {
        return isAvailable(1);
    }

    /** Ја намалува залихата при нарачка. За услуги не прави ништо. */
    public void decreaseStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Количината мора да биде позитивна");
        }
        if (isService()) {
            return;
        }
        if (stock < quantity) {
            throw new InsufficientStockException(name, stock);
        }
        stock -= quantity;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }

    public ProductType getType() {
        return type;
    }

    public VatRate getVatRate() {
        return vatRate;
    }

    public int getDiscountPercent() {
        return discountPercent;
    }

    public Category getCategory() {
        return category;
    }

    public String getSupplierSku() {
        return supplierSku;
    }

    public void setSupplierSku(String supplierSku) {
        this.supplierSku = supplierSku;
    }
}
