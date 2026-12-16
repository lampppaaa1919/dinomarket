package com.dinomarket.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Резултат од пресметката на кошничката.
 *
 * @param subtotal       збир на ставките (нето, по попусти на производи)
 * @param couponDiscount попуст од купонот
 * @param vat            вкупен ДДВ
 * @param shipping       трошок за достава
 * @param total          subtotal - couponDiscount + vat + shipping
 * @param appliedCoupon  код на применетиот купон, или null
 * @param couponRejected true ако има купон, но не е применет (на пр. износот е под минимумот)
 */
public record PriceSummary(List<LineCalculation> lines,
                           BigDecimal subtotal,
                           BigDecimal couponDiscount,
                           BigDecimal vat,
                           BigDecimal shipping,
                           BigDecimal total,
                           String appliedCoupon,
                           boolean couponRejected) {
}
