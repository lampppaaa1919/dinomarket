package com.dinomarket.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Завршена нарачка. (Се вика CustomerOrder бидејќи ORDER е резервиран збор во SQL.) */
@Entity
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime createdAt;

    @ElementCollection
    private List<OrderLine> lines = new ArrayList<>();

    private String couponCode;

    @Column(precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(precision = 12, scale = 2)
    private BigDecimal discount;

    @Column(precision = 12, scale = 2)
    private BigDecimal vat;

    @Column(precision = 12, scale = 2)
    private BigDecimal shipping;

    @Column(precision = 12, scale = 2)
    private BigDecimal total;

    protected CustomerOrder() {
    }

    public CustomerOrder(List<OrderLine> lines, String couponCode, BigDecimal subtotal, BigDecimal discount,
                         BigDecimal vat, BigDecimal shipping, BigDecimal total) {
        this.createdAt = LocalDateTime.now();
        this.lines = new ArrayList<>(lines);
        this.couponCode = couponCode;
        this.subtotal = subtotal;
        this.discount = discount;
        this.vat = vat;
        this.shipping = shipping;
        this.total = total;
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<OrderLine> getLines() {
        return lines;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getVat() {
        return vat;
    }

    public BigDecimal getShipping() {
        return shipping;
    }

    public BigDecimal getTotal() {
        return total;
    }
}
