package com.dinomarket.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Кошничка на корисникот. Се чува во HTTP сесијата (не во базата).
 * Чува само id на производ → количина; цените секогаш се читаат свежи од базата.
 */
public class Cart implements Serializable {

    private final Map<Long, Integer> items = new LinkedHashMap<>();
    private String couponCode;

    public int getQuantity(Long productId) {
        return items.getOrDefault(productId, 0);
    }

    public void setQuantity(Long productId, int quantity) {
        if (quantity <= 0) {
            items.remove(productId);
        } else {
            items.put(productId, quantity);
        }
    }

    public void remove(Long productId) {
        items.remove(productId);
    }

    public boolean contains(Long productId) {
        return items.containsKey(productId);
    }

    /** Мапа id → количина (само за читање). */
    public Map<Long, Integer> getItems() {
        return Collections.unmodifiableMap(items);
    }

    /** Вкупен број на парчиња во кошничката. */
    public int getTotalQuantity() {
        return items.values().stream().mapToInt(Integer::intValue).sum();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public String getCouponCode() {
        return couponCode;
    }

    public void setCouponCode(String couponCode) {
        this.couponCode = couponCode;
    }

    public void clear() {
        items.clear();
        couponCode = null;
    }
}
