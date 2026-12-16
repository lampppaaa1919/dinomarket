package com.dinomarket.service;

import com.dinomarket.model.Coupon;
import com.dinomarket.model.Product;
import com.dinomarket.model.ProductType;
import com.dinomarket.model.VatRate;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.statistics.Statistics;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ⭐ Property-based тестови со jqwik.
 *
 * <p>Наместо неколку рачно избрани примери (како во PriceCalculatorTest), тука
 * опишуваме СВОЈСТВА што мора секогаш да важат. jqwik автоматски генерира
 * 1000 случајни кошнички, производи и купони за секое својство. Ако најде пример
 * што го крши својството, го „намалува“ (shrinking) до наједноставниот таков пример
 * и го печати.</p>
 *
 * <p>Генераторите се во методите со @Provide.</p>
 */
class PriceCalculatorPropertiesTest {

    private final PriceCalculator calculator = new PriceCalculator();

    // =====================================================================
    // Својства
    // =====================================================================

    @Property
    @Label("Вкупниот износ никогаш не е негативен")
    void totalIsNeverNegative(@ForAll("carts") List<PricedItem> items, @ForAll("coupons") Coupon coupon) {
        PriceSummary s = calculator.calculate(items, coupon);
        assertThat(s.total()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
    }

    @Property
    @Label("Вкупно = меѓузбир − купон + ДДВ + достава (точно, до денар)")
    void totalMatchesFormula(@ForAll("carts") List<PricedItem> items, @ForAll("coupons") Coupon coupon) {
        PriceSummary s = calculator.calculate(items, coupon);
        BigDecimal expected = s.subtotal().subtract(s.couponDiscount()).add(s.vat()).add(s.shipping());
        assertThat(s.total()).isEqualByComparingTo(expected);
    }

    @Property
    @Label("Попустот од купон е помеѓу 0 и меѓузбирот")
    void couponDiscountIsBounded(@ForAll("carts") List<PricedItem> items, @ForAll("coupons") Coupon coupon) {
        PriceSummary s = calculator.calculate(items, coupon);
        assertThat(s.couponDiscount())
                .isGreaterThanOrEqualTo(BigDecimal.ZERO)
                .isLessThanOrEqualTo(s.subtotal());

        Statistics.label("купон").collect(
                coupon == null ? "без купон" : s.appliedCoupon() != null ? "применет" : "одбиен");
    }

    @Property
    @Label("Меѓузбирот е збир на ставките")
    void subtotalIsSumOfLines(@ForAll("carts") List<PricedItem> items) {
        PriceSummary s = calculator.calculate(items, null);
        BigDecimal sum = s.lines().stream().map(LineCalculation::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(s.subtotal()).isEqualByComparingTo(sum);
        assertThat(s.lines()).hasSameSizeAs(items);
    }

    @Property
    @Label("ДДВ е помеѓу 0 и 18% од износот по купонот (+ грешка од заокружување)")
    void vatIsBounded(@ForAll("carts") List<PricedItem> items, @ForAll("coupons") Coupon coupon) {
        PriceSummary s = calculator.calculate(items, coupon);
        BigDecimal base = s.subtotal().subtract(s.couponDiscount());
        // секоја ставка може да заокружи за најмногу 0,005 нагоре
        BigDecimal roundingTolerance = new BigDecimal("0.005").multiply(BigDecimal.valueOf(items.size()));
        BigDecimal maxVat = base.multiply(new BigDecimal("0.18")).add(roundingTolerance);

        assertThat(s.vat()).isGreaterThanOrEqualTo(BigDecimal.ZERO).isLessThanOrEqualTo(maxVat);
    }

    @Property
    @Label("Доставата е секогаш 0 или 150")
    void shippingIsZeroOrFee(@ForAll("carts") List<PricedItem> items, @ForAll("coupons") Coupon coupon) {
        BigDecimal shipping = calculator.calculate(items, coupon).shipping();
        assertThat(shipping).isIn(new BigDecimal("0.00"), new BigDecimal("150.00"));

        Statistics.label("достава").collect(shipping.signum() == 0 ? "бесплатна" : "150 ден.");
    }

    @Property
    @Label("Кошничка само со услуги никогаш нема достава")
    void servicesNeverShip(@ForAll("serviceCarts") List<PricedItem> items, @ForAll("coupons") Coupon coupon) {
        assertThat(calculator.calculate(items, coupon).shipping()).isEqualByComparingTo("0");
    }

    @Property
    @Label("Цената по попуст е помеѓу 10% и 100% од оригиналната")
    void discountedPriceIsBounded(@ForAll("products") Product product) {
        BigDecimal discounted = calculator.discountedUnitPrice(product);
        BigDecimal min = product.getPrice().multiply(new BigDecimal("0.10")).subtract(new BigDecimal("0.01"));

        assertThat(discounted)
                .isLessThanOrEqualTo(product.getPrice())
                .isGreaterThanOrEqualTo(min);
    }

    @Property
    @Label("Едно парче повеќе никогаш не чини помалку (и на границата од 10 парчиња)")
    void moreItemsNeverCostLess(@ForAll("products") Product product,
                                @ForAll @IntRange(min = 1, max = 98) int quantity) {
        BigDecimal current = calculator.calculateLine(product, quantity).lineTotal();
        BigDecimal next = calculator.calculateLine(product, quantity + 1).lineTotal();
        assertThat(next).isGreaterThanOrEqualTo(current);
    }

    /**
     * Деловно правило: „Купонот никогаш не смее да ја зголеми цената што ја плаќа купувачот.“
     * Споредува ВКУПНА цена, вклучително и доставата.
     *
     * <p><b>Баг пронајден со ова својство:</b> во првата верзија прагот за бесплатна достава
     * се проверуваше на износот ПО купонот. jqwik најде контрапример (по shrinking: производ
     * од 3.000 ден. + купон 1%): без купон 3.540 ден. (бесплатна достава), со купон 3.654,60 ден.
     * (2.970 &lt; 3.000 → достава 150). Поправено во PriceCalculator: прагот се проверува на
     * меѓузбирот пред купонот. Регресиски тест: PriceCalculatorTest → Regression.</p>
     */
    @Property
    @Label("Купонот никогаш не ја зголемува вкупната цена (вклучително и доставата)")
    void couponNeverIncreasesTotal(@ForAll("pricesAroundFreeShipping") BigDecimal price,
                                   @ForAll @IntRange(min = 1, max = 50) int percent) {
        List<PricedItem> items = List.of(new PricedItem(
                new Product("Производ", "", price, 10, ProductType.PRODUCT, VatRate.STANDARD, 0, null), 1));

        BigDecimal withoutCoupon = calculator.calculate(items, null).total();
        BigDecimal withCoupon = calculator.calculate(items, new Coupon("TEST", percent, BigDecimal.ZERO, true)).total();

        assertThat(withCoupon).isLessThanOrEqualTo(withoutCoupon);
    }

    // =====================================================================
    // Генератори
    // =====================================================================

    @Provide
    Arbitrary<Product> products() {
        Arbitrary<BigDecimal> prices = Arbitraries.bigDecimals()
                .between(BigDecimal.ZERO, new BigDecimal("100000"))
                .ofScale(2);
        Arbitrary<Integer> discounts = Arbitraries.integers().between(0, 90);
        Arbitrary<ProductType> types = Arbitraries.of(ProductType.class);
        Arbitrary<VatRate> vatRates = Arbitraries.of(VatRate.class);

        return Combinators.combine(prices, discounts, types, vatRates)
                .as((price, discount, type, vat) ->
                        new Product("Генериран", "", price, 1000, type, vat, discount, null));
    }

    @Provide
    Arbitrary<List<PricedItem>> carts() {
        Arbitrary<Integer> quantities = Arbitraries.integers().between(1, 99);
        return Combinators.combine(products(), quantities).as((product, quantity) -> new PricedItem(product, quantity))
                .list().ofMinSize(0).ofMaxSize(8);
    }

    @Provide
    Arbitrary<List<PricedItem>> serviceCarts() {
        Arbitrary<Product> services = Arbitraries.bigDecimals()
                .between(BigDecimal.ZERO, new BigDecimal("10000")).ofScale(2)
                .map(price -> new Product("Услуга", "", price, 0, ProductType.SERVICE, VatRate.STANDARD, 0, null));
        return Combinators.combine(services, Arbitraries.integers().between(1, 99)).as((product, quantity) -> new PricedItem(product, quantity))
                .list().ofMinSize(1).ofMaxSize(5);
    }

    /** Купони со случаен процент, минимум и активност; во 20% од случаите нема купон (null). */
    @Provide
    Arbitrary<Coupon> coupons() {
        Arbitrary<Integer> percents = Arbitraries.integers().between(1, 50);
        Arbitrary<BigDecimal> minimums = Arbitraries.bigDecimals()
                .between(BigDecimal.ZERO, new BigDecimal("20000")).ofScale(0);
        Arbitrary<Boolean> active = Arbitraries.of(true, true, true, false); // 75% активни

        return Combinators.combine(percents, minimums, active)
                .as((percent, min, isActive) -> new Coupon("GEN", percent, min, isActive))
                .injectNull(0.2);
    }

    /** Цени околу прагот за бесплатна достава (3.000 ден.). */
    @Provide
    Arbitrary<BigDecimal> pricesAroundFreeShipping() {
        return Arbitraries.bigDecimals()
                .between(new BigDecimal("2900"), new BigDecimal("3300"))
                .ofScale(2);
    }

    /**
     * Проверка на самите генератори: дали случајните производи ги покриваат сите
     * типови, стапки на ДДВ и ценовни опсези. jqwik ја печати распределбата во конзолата.
     */
    @Property
    @Label("Генераторот покрива сите типови, ДДВ стапки и цени")
    void generatorCoversAllPartitions(@ForAll("products") Product product) {
        assertThat(calculator.discountedUnitPrice(product)).isGreaterThanOrEqualTo(BigDecimal.ZERO);

        Statistics.label("тип").collect(product.getType());
        Statistics.label("ДДВ").collect(product.getVatRate());
        Statistics.label("цена").collect(product.getPrice().compareTo(new BigDecimal("1000")) > 0 ? "над 1.000" : "до 1.000");
        Statistics.label("попуст").collect(product.getDiscountPercent() == 0 ? "без попуст" : "со попуст");
    }
}
