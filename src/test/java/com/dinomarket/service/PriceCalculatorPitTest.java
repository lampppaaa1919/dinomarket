package com.dinomarket.service;

import com.dinomarket.model.Coupon;
import com.dinomarket.model.Product;
import com.dinomarket.model.ProductType;
import com.dinomarket.model.VatRate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PriceCalculatorPitTest {

    private final PriceCalculator calculator = new PriceCalculator();

    @Test
    void discountedPriceWith10Percent() {
        Product product = product("1000", 10);
        BigDecimal result = calculator.discountedUnitPrice(product);
        assertThat(result).isEqualByComparingTo("900.00");
    }

    @Test
    void noDiscount() {
        Product product = product("500", 0);
        BigDecimal result = calculator.discountedUnitPrice(product);
        assertThat(result).isEqualByComparingTo("500.00");
    }

    @Test
    void bulkDiscountAppliesAt10Items() {
        Product product = product("100", 0);
        var summary = calculator.calculate(
                List.of(new PricedItem(product, 10)), null);
        assertThat(summary.lines().get(0).bulkDiscount()).isTrue();
    }

    @Test
    void freeShippingOverThreshold() {
        Product product = product("3000", 0);
        var summary = calculator.calculate(
                List.of(new PricedItem(product, 1)), null);
        assertThat(summary.shipping()).isEqualByComparingTo("0");
    }

    @Test
    void shippingAppliedUnderThreshold() {
        Product product = product("1000", 0);
        var summary = calculator.calculate(
                List.of(new PricedItem(product, 1)), null);
        assertThat(summary.shipping()).isEqualByComparingTo("150");
    }

    @Test
    void couponReducesTotal() {
        Product product = product("2000", 0);
        Coupon coupon = new Coupon("TEST10", 10, BigDecimal.ZERO, true);
        var without = calculator.calculate(List.of(new PricedItem(product, 1)), null);
        var with = calculator.calculate(List.of(new PricedItem(product, 1)), coupon);
        assertThat(with.total()).isLessThan(without.total());
    }

    private Product product(String price, int discountPercent) {
        return new Product("Test", "desc", new BigDecimal(price), 10,
                ProductType.PRODUCT, VatRate.STANDARD, discountPercent, null);
    }
}