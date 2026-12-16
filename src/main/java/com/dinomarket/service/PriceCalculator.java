package com.dinomarket.service;

import com.dinomarket.model.Coupon;
import com.dinomarket.model.Product;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Пресметка на цени. Нема зависности (база, сесија...), па е идеална за unit тестирање.
 *
 * <p>Правила:</p>
 * <ol>
 *   <li>Цена по единица = цена × (100 − попуст на производот) / 100, заокружено на 2 децимали.</li>
 *   <li>Попуст за количина: за {@value #BULK_THRESHOLD}+ парчиња од ист производ,
 *       ставката добива дополнителни {@value #BULK_DISCOUNT_PERCENT}% попуст.</li>
 *   <li>Купон: процентуален попуст на целата нарачка, само ако купонот е активен
 *       и меѓузбирот е најмалку минималниот износ на купонот.</li>
 *   <li>ДДВ: се пресметува по ставка, на износот по купонот, според стапката на производот.</li>
 *   <li>Достава: {@value #SHIPPING_FEE} ден. ако кошничката содржи барем еден физички производ
 *       и меѓузбирот (ПРЕД купонот) е помал од {@value #FREE_SHIPPING_THRESHOLD} ден.; инаку бесплатна.
 *       Нарачка само со услуги нема достава. Прагот се проверува пред купонот за купонот
 *       никогаш да не ја зголеми цената (баг пронајден со jqwik, види README).</li>
 *   <li>Вкупно = меѓузбир − попуст од купон + ДДВ + достава.</li>
 * </ol>
 */
@Component
public class PriceCalculator {

    public static final int BULK_THRESHOLD = 10;
    public static final int BULK_DISCOUNT_PERCENT = 5;
    public static final int FREE_SHIPPING_THRESHOLD = 3000;
    public static final int SHIPPING_FEE = 150;

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Цена по единица по попустот на производот (без попуст за количина, купон и ДДВ). */
    public BigDecimal discountedUnitPrice(Product product) {
        return applyPercentDiscount(scale(product.getPrice()), product.getDiscountPercent());
    }

    public LineCalculation calculateLine(Product product, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Количината мора да биде позитивна");
        }
        BigDecimal unitPrice = scale(product.getPrice());
        BigDecimal discountedUnitPrice = discountedUnitPrice(product);

        BigDecimal lineTotal = discountedUnitPrice.multiply(BigDecimal.valueOf(quantity));
        boolean bulk = quantity >= BULK_THRESHOLD;
        if (bulk) {
            lineTotal = applyPercentDiscount(lineTotal, BULK_DISCOUNT_PERCENT);
        }
        return new LineCalculation(product, quantity, unitPrice, discountedUnitPrice, bulk, scale(lineTotal));
    }

    /**
     * @param items  ставки во кошничката
     * @param coupon купон или null
     */
    public PriceSummary calculate(List<PricedItem> items, Coupon coupon) {
        List<LineCalculation> lines = new ArrayList<>();
        BigDecimal subtotal = zero();
        for (PricedItem item : items) {
            LineCalculation line = calculateLine(item.product(), item.quantity());
            lines.add(line);
            subtotal = subtotal.add(line.lineTotal());
        }

        boolean couponApplies = coupon != null
                && coupon.isActive()
                && subtotal.compareTo(coupon.getMinOrderAmount()) >= 0;
        int couponPercent = couponApplies ? coupon.getPercent() : 0;

        BigDecimal afterCoupon = zero();
        BigDecimal vat = zero();
        boolean hasPhysicalProduct = false;
        for (LineCalculation line : lines) {
            BigDecimal lineAfterCoupon = applyPercentDiscount(line.lineTotal(), couponPercent);
            afterCoupon = afterCoupon.add(lineAfterCoupon);
            vat = vat.add(percentOf(lineAfterCoupon, line.product().getVatRate().getPercent()));
            if (!line.product().isService()) {
                hasPhysicalProduct = true;
            }
        }

        BigDecimal couponDiscount = subtotal.subtract(afterCoupon);
        // Прагот за бесплатна достава се проверува на меѓузбирот ПРЕД купонот.
        // (Порано беше afterCoupon, па купон можеше да ја активира доставата и да ја зголеми цената.)
        BigDecimal shipping = calculateShipping(subtotal, hasPhysicalProduct);
        BigDecimal total = afterCoupon.add(vat).add(shipping);

        return new PriceSummary(
                lines,
                subtotal,
                couponDiscount,
                vat,
                shipping,
                total,
                couponApplies ? coupon.getCode() : null,
                coupon != null && !couponApplies);
    }

    BigDecimal calculateShipping(BigDecimal subtotal, boolean hasPhysicalProduct) {
        if (!hasPhysicalProduct) {
            return zero();
        }
        if (subtotal.compareTo(BigDecimal.valueOf(FREE_SHIPPING_THRESHOLD)) >= 0) {
            return zero();
        }
        return scale(BigDecimal.valueOf(SHIPPING_FEE));
    }

    /** amount × (100 − percent) / 100 */
    static BigDecimal applyPercentDiscount(BigDecimal amount, int percent) {
        return scale(amount.multiply(BigDecimal.valueOf(100 - percent)).divide(HUNDRED));
    }

    /** amount × percent / 100 */
    static BigDecimal percentOf(BigDecimal amount, int percent) {
        return scale(amount.multiply(BigDecimal.valueOf(percent)).divide(HUNDRED));
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2);
    }
}
