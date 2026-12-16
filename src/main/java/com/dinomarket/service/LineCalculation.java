package com.dinomarket.service;

import com.dinomarket.model.Product;

import java.math.BigDecimal;

/**
 * Пресметка за една ставка во кошничката.
 *
 * @param unitPrice           оригинална нето цена по единица
 * @param discountedUnitPrice цена по единица по попустот на производот
 * @param bulkDiscount        дали е применет попуст за количина (10+ парчиња)
 * @param lineTotal           нето износ за ставката (без купон и ДДВ)
 */
public record LineCalculation(Product product,
                              int quantity,
                              BigDecimal unitPrice,
                              BigDecimal discountedUnitPrice,
                              boolean bulkDiscount,
                              BigDecimal lineTotal) {
}
