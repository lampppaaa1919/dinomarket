package com.dinomarket.model;

import jakarta.persistence.*;

import java.math.BigDecimal;

/** Купон за попуст на целата нарачка. Важи само ако износот е најмалку minOrderAmount. */
@Entity
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    /** Попуст во проценти (1–50). */
    private int percent;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal minOrderAmount;

    private boolean active;

    protected Coupon() {
    }

    public Coupon(String code, int percent, BigDecimal minOrderAmount, boolean active) {
        if (percent < 1 || percent > 50) {
            throw new IllegalArgumentException("Попустот на купонот мора да биде помеѓу 1 и 50%");
        }
        this.code = code.toUpperCase();
        this.percent = percent;
        this.minOrderAmount = minOrderAmount;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public int getPercent() {
        return percent;
    }

    public BigDecimal getMinOrderAmount() {
        return minOrderAmount;
    }

    public boolean isActive() {
        return active;
    }
}
