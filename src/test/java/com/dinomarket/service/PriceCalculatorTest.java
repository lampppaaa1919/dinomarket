package com.dinomarket.service;

import com.dinomarket.model.Coupon;
import com.dinomarket.model.Product;
import com.dinomarket.model.ProductType;
import com.dinomarket.model.VatRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit тестови за PriceCalculator со JUnit 5 и AssertJ.
 * Секој тест проверува едно правило од README.md со конкретен пример
 * (example-based testing). Spring не се стартува, па тестовите траат милисекунди.
 */
@DisplayName("PriceCalculator: пресметка на цени")
class PriceCalculatorTest {

    private final PriceCalculator calculator = new PriceCalculator();

    // ---------- Помошни методи за креирање тест податоци ----------

    private static Product product(String price, int discountPercent) {
        return new Product("Производ", "", new BigDecimal(price), 100,
                ProductType.PRODUCT, VatRate.STANDARD, discountPercent, null);
    }

    private static Product product(String price, VatRate vat) {
        return new Product("Производ", "", new BigDecimal(price), 100, ProductType.PRODUCT, vat, 0, null);
    }

    private static Product service(String price) {
        return new Product("Услуга", "", new BigDecimal(price), 0,
                ProductType.SERVICE, VatRate.STANDARD, 0, null);
    }

    private static Coupon coupon(int percent, String minOrder, boolean active) {
        return new Coupon("TEST", percent, new BigDecimal(minOrder), active);
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    // =====================================================================
    @Nested
    @DisplayName("Правило 1: попуст на производ")
    class ProductDiscount {

        @Test
        @DisplayName("10% попуст: 54.990 → 49.491")
        void appliesProductDiscount() {
            assertThat(calculator.discountedUnitPrice(product("54990", 10)))
                    .isEqualByComparingTo("49491.00");
        }

        @Test
        @DisplayName("Без попуст цената останува иста")
        void noDiscountKeepsPrice() {
            assertThat(calculator.discountedUnitPrice(product("1490", 0)))
                    .isEqualByComparingTo("1490.00");
        }

        @Test
        @DisplayName("Заокружување HALF_UP на 2 децимали: 0,05 со 50% → 0,03")
        void roundsHalfUp() {
            assertThat(calculator.discountedUnitPrice(product("0.05", 50)))
                    .isEqualByComparingTo("0.03");
        }

        @ParameterizedTest(name = "цена {0}, попуст {1}% → {2}")
        @CsvSource({
                "1000, 0,  1000.00",
                "1000, 1,  990.00",
                "1000, 10, 900.00",
                "1000, 25, 750.00",
                "1000, 90, 100.00",   // граничен случај: максимален дозволен попуст
                "790,  20, 632.00"
        })
        void discountTable(String price, int discount, String expected) {
            assertThat(calculator.discountedUnitPrice(product(price, discount)))
                    .isEqualByComparingTo(expected);
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Правило 2: попуст за количина (10+ парчиња → −5%)")
    class BulkDiscount {

        @Test
        @DisplayName("9 парчиња: без попуст за количина (граница − 1)")
        void nineItemsNoBulk() {
            LineCalculation line = calculator.calculateLine(product("70", 0), 9);
            assertThat(line.bulkDiscount()).isFalse();
            assertThat(line.lineTotal()).isEqualByComparingTo("630.00");
        }

        @Test
        @DisplayName("10 парчиња: попуст 5% (точно на границата)")
        void tenItemsGetBulk() {
            LineCalculation line = calculator.calculateLine(product("70", 0), 10);
            assertThat(line.bulkDiscount()).isTrue();
            assertThat(line.lineTotal()).isEqualByComparingTo("665.00"); // 700 − 5%
        }

        @Test
        @DisplayName("Попустот за количина се додава на попустот на производот")
        void bulkStacksWithProductDiscount() {
            // 790 − 20% = 632 по парче; 632 × 10 = 6320; −5% = 6004
            LineCalculation line = calculator.calculateLine(product("790", 20), 10);
            assertThat(line.discountedUnitPrice()).isEqualByComparingTo("632.00");
            assertThat(line.lineTotal()).isEqualByComparingTo("6004.00");
        }

        @ParameterizedTest(name = "количина {0} → невалидна")
        @CsvSource({"0", "-1", "-100"})
        void rejectsNonPositiveQuantity(int quantity) {
            assertThatThrownBy(() -> calculator.calculateLine(product("100", 0), quantity))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Правило 3: купони")
    class Coupons {

        // 2 × глушец: (790 − 20%) × 2 = 1264
        private final List<PricedItem> twoMice = List.of(new PricedItem(product("790", 20), 2));

        @Test
        @DisplayName("Активен купон над минимумот се применува")
        void appliesValidCoupon() {
            PriceSummary s = calculator.calculate(twoMice, coupon(10, "1000", true));

            assertThat(s.subtotal()).isEqualByComparingTo("1264.00");
            assertThat(s.couponDiscount()).isEqualByComparingTo("126.40");
            assertThat(s.appliedCoupon()).isEqualTo("TEST");
            assertThat(s.couponRejected()).isFalse();
        }

        @Test
        @DisplayName("Купон точно на минимумот се применува (граничен случај)")
        void appliesCouponAtExactMinimum() {
            PriceSummary s = calculator.calculate(twoMice, coupon(10, "1264", true));
            assertThat(s.appliedCoupon()).isEqualTo("TEST");
        }

        @Test
        @DisplayName("Купон под минимумот не се применува")
        void rejectsCouponBelowMinimum() {
            PriceSummary s = calculator.calculate(twoMice, coupon(10, "1264.01", true));

            assertThat(s.couponDiscount()).isEqualByComparingTo("0");
            assertThat(s.appliedCoupon()).isNull();
            assertThat(s.couponRejected()).isTrue();
        }

        @Test
        @DisplayName("Неактивен купон не се применува")
        void rejectsInactiveCoupon() {
            PriceSummary s = calculator.calculate(twoMice, coupon(25, "0", false));
            assertThat(s.couponDiscount()).isEqualByComparingTo("0");
            assertThat(s.couponRejected()).isTrue();
        }

        @Test
        @DisplayName("Без купон: couponRejected е false")
        void noCoupon() {
            PriceSummary s = calculator.calculate(twoMice, null);
            assertThat(s.couponRejected()).isFalse();
            assertThat(s.appliedCoupon()).isNull();
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Правило 4: ДДВ")
    class Vat {

        @ParameterizedTest(name = "{0} ({1}%) на 1000 ден. → {2}")
        @CsvSource({
                "STANDARD,     18, 180.00",
                "REDUCED,      10, 100.00",
                "PREFERENTIAL, 5,  50.00"
        })
        void vatPerRate(VatRate rate, int percent, String expectedVat) {
            assertThat(rate.getPercent()).isEqualTo(percent);
            PriceSummary s = calculator.calculate(List.of(new PricedItem(product("1000", rate), 1)), null);
            assertThat(s.vat()).isEqualByComparingTo(expectedVat);
        }

        @Test
        @DisplayName("Различни стапки во иста кошничка се пресметуваат одделно")
        void mixedRates() {
            List<PricedItem> items = List.of(
                    new PricedItem(product("1000", VatRate.STANDARD), 1),       // 180
                    new PricedItem(product("1000", VatRate.PREFERENTIAL), 1));  //  50
            assertThat(calculator.calculate(items, null).vat()).isEqualByComparingTo("230.00");
        }

        @Test
        @DisplayName("ДДВ се пресметува на износот ПО купонот")
        void vatAfterCoupon() {
            // 1264 − 10% = 1137,60; ДДВ 18% = 204,768 → 204,77
            PriceSummary s = calculator.calculate(
                    List.of(new PricedItem(product("790", 20), 2)), coupon(10, "1000", true));
            assertThat(s.vat()).isEqualByComparingTo("204.77");
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Правила 5–6: достава")
    class Shipping {

        @ParameterizedTest(name = "износ {0} → достава {1}")
        @CsvSource({
                "100,     150.00",
                "2999.99, 150.00",   // граница − 0,01
                "3000,    0.00",     // точно на границата → бесплатна
                "3000.01, 0.00",
                "50000,   0.00"
        })
        void shippingThreshold(String price, String expectedShipping) {
            PriceSummary s = calculator.calculate(List.of(new PricedItem(product(price, 0), 1)), null);
            assertThat(s.shipping()).isEqualByComparingTo(expectedShipping);
        }

        @Test
        @DisplayName("Само услуги → нема достава, без разлика на износот")
        void servicesOnlyNoShipping() {
            PriceSummary s = calculator.calculate(List.of(new PricedItem(service("100"), 1)), null);
            assertThat(s.shipping()).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("Услуга + евтин производ → има достава")
        void serviceAndProductHasShipping() {
            List<PricedItem> items = List.of(
                    new PricedItem(service("1500"), 1),
                    new PricedItem(product("100", 0), 1));
            assertThat(calculator.calculate(items, null).shipping()).isEqualByComparingTo("150.00");
        }

        @Test
        @DisplayName("Празна кошничка: сè е нула, без достава")
        void emptyCart() {
            PriceSummary s = calculator.calculate(List.of(), null);
            assertThat(s.subtotal()).isEqualByComparingTo("0");
            assertThat(s.shipping()).isEqualByComparingTo("0");
            assertThat(s.total()).isEqualByComparingTo("0");
            assertThat(s.lines()).isEmpty();
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Правило 7: вкупен износ")
    class Total {

        @Test
        @DisplayName("Цел пример: 2 × полнач со купон DINO10 = 3.314,76")
        void fullExample() {
            Product charger = product("1490", 0);
            PriceSummary s = calculator.calculate(
                    List.of(new PricedItem(charger, 2)), coupon(10, "1000", true));

            assertThat(s.subtotal()).isEqualByComparingTo("2980.00");
            assertThat(s.couponDiscount()).isEqualByComparingTo("298.00");
            assertThat(s.vat()).isEqualByComparingTo("482.76");
            assertThat(s.shipping()).isEqualByComparingTo("150.00");
            assertThat(s.total()).isEqualByComparingTo("3314.76");
        }

        @Test
        @DisplayName("Услуга 1.500 + ДДВ 18% = 1.770, без достава")
        void serviceTotal() {
            PriceSummary s = calculator.calculate(List.of(new PricedItem(service("1500"), 1)), null);
            assertThat(s.total()).isEqualByComparingTo("1770.00");
        }

        @Test
        @DisplayName("Вкупно = меѓузбир − купон + ДДВ + достава")
        void totalFormula() {
            PriceSummary s = calculator.calculate(List.of(
                    new PricedItem(product("54990", 10), 1),
                    new PricedItem(product("70", 0), 12),
                    new PricedItem(service("800"), 1)), coupon(5, "0", true));

            BigDecimal expected = s.subtotal().subtract(s.couponDiscount()).add(s.vat()).add(s.shipping());
            assertThat(s.total()).isEqualByComparingTo(expected);
            assertThat(s.lines()).hasSize(3);
            assertThat(money("0")).isLessThan(s.total());
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Регресиски тестови (пронајдени багови)")
    class Regression {

        /**
         * Баг #1, пронајден со jqwik (PriceCalculatorPropertiesTest.couponNeverIncreasesTotal).
         * Ова е смалениот контрапример што го испечати jqwik, сочуван како фиксен тест,
         * за багот никогаш повторно да не се врати незабележано.
         */
        @Test
        @DisplayName("Баг #1: 3.000 ден. + купон 1% не смее да чини повеќе од без купон")
        void couponDoesNotTriggerShipping() {
            List<PricedItem> items = List.of(new PricedItem(product("3000", 0), 1));

            PriceSummary without = calculator.calculate(items, null);
            PriceSummary with = calculator.calculate(items, coupon(1, "0", true));

            assertThat(without.total()).isEqualByComparingTo("3540.00");
            // пред поправката: 2.970 + 534,60 ДДВ + 150 достава = 3.654,60 (повеќе од без купон!)
            assertThat(with.shipping()).isEqualByComparingTo("0");
            assertThat(with.total()).isEqualByComparingTo("3504.60");
            assertThat(with.total()).isLessThan(without.total());
        }

        @Test
        @DisplayName("Прагот за достава се проверува на меѓузбирот пред купонот")
        void shippingThresholdUsesSubtotalBeforeCoupon() {
            // меѓузбир 3.200 ≥ 3.000 → бесплатна достава, иако по купонот износот е 2.880
            PriceSummary s = calculator.calculate(
                    List.of(new PricedItem(product("3200", 0), 1)), coupon(10, "0", true));

            assertThat(s.couponDiscount()).isEqualByComparingTo("320.00");
            assertThat(s.shipping()).isEqualByComparingTo("0");
            assertThat(s.total()).isEqualByComparingTo("3398.40");
        }

        @Test
        @DisplayName("Купон под прагот за достава: доставата останува, цената се намалува")
        void couponBelowThresholdStillReducesTotal() {
            List<PricedItem> items = List.of(new PricedItem(product("2000", 0), 1));

            PriceSummary without = calculator.calculate(items, null);                 // 2.000 + 360 + 150
            PriceSummary with = calculator.calculate(items, coupon(10, "0", true));   // 1.800 + 324 + 150

            assertThat(without.total()).isEqualByComparingTo("2510.00");
            assertThat(with.total()).isEqualByComparingTo("2274.00");
        }
    }
}
