package com.dinomarket.supplier;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * Производ како што го враќа API-то на добавувачот (JSON).
 * Намерно е одвоен од ентитетот Product: форматот го одредува добавувачот, не ние.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SupplierProduct(String sku,
                              String name,
                              String description,
                              BigDecimal price,
                              Integer stock,
                              Integer vatPercent,
                              String category) {
}
