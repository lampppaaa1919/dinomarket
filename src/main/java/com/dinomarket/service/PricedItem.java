package com.dinomarket.service;

import com.dinomarket.model.Product;

/** Производ + количина, влез во {@link PriceCalculator}. */
public record PricedItem(Product product, int quantity) {
}
