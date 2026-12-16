package com.dinomarket.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/** Ставка во завршена нарачка (снимка на името и цената во моментот на нарачката). */
@Embeddable
public class OrderLine {

    private String productName;

    private int quantity;

    @Column(precision = 12, scale = 2)
    private BigDecimal lineTotal;

    protected OrderLine() {
    }

    public OrderLine(String productName, int quantity, BigDecimal lineTotal) {
        this.productName = productName;
        this.quantity = quantity;
        this.lineTotal = lineTotal;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}
