package com.dinomarket.service;

import com.dinomarket.exception.InsufficientStockException;
import com.dinomarket.exception.InvalidCouponException;
import com.dinomarket.exception.InvalidQuantityException;
import com.dinomarket.exception.NotFoundException;
import com.dinomarket.model.Cart;
import com.dinomarket.model.Coupon;
import com.dinomarket.model.Product;
import com.dinomarket.repository.CouponRepository;
import com.dinomarket.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Операции над кошничката: додавање, одземање, менување количина, купони.
 * Секоја промена ја проверува залихата.
 */
@Service
@Transactional(readOnly = true)
public class CartService {

    /** Максимална количина од еден производ во кошничката. */
    public static final int MAX_QUANTITY_PER_ITEM = 99;

    private final ProductRepository productRepository;
    private final CouponRepository couponRepository;
    private final PriceCalculator priceCalculator;

    public CartService(ProductRepository productRepository,
                       CouponRepository couponRepository,
                       PriceCalculator priceCalculator) {
        this.productRepository = productRepository;
        this.couponRepository = couponRepository;
        this.priceCalculator = priceCalculator;
    }

    /** Додава quantity парчиња. Ако производот веќе е во кошничката, количините се собираат. */
    public void addItem(Cart cart, Long productId, int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY_PER_ITEM) {
            throw new InvalidQuantityException(quantity, MAX_QUANTITY_PER_ITEM);
        }
        setQuantity(cart, productId, cart.getQuantity(productId) + quantity);
    }

    /** Поставува точна количина. 0 го отстранува производот. */
    public void updateQuantity(Cart cart, Long productId, int quantity) {
        if (quantity == 0) {
            cart.remove(productId);
            return;
        }
        setQuantity(cart, productId, quantity);
    }

    /** Намалува за 1; ако количината стане 0, производот се отстранува. */
    public void decreaseItem(Cart cart, Long productId) {
        cart.setQuantity(productId, cart.getQuantity(productId) - 1);
    }

    public void removeItem(Cart cart, Long productId) {
        cart.remove(productId);
    }

    public void applyCoupon(Cart cart, String code) {
        if (code == null || code.isBlank()) {
            throw new InvalidCouponException("");
        }
        Coupon coupon = couponRepository.findByCodeIgnoreCase(code.trim())
                .filter(Coupon::isActive)
                .orElseThrow(() -> new InvalidCouponException(code.trim()));
        cart.setCouponCode(coupon.getCode());
    }

    public void removeCoupon(Cart cart) {
        cart.setCouponCode(null);
    }

    /** Ги враќа ставките со вчитани производи. Производи што веќе не постојат се прескокнуваат. */
    public List<PricedItem> getItems(Cart cart) {
        List<PricedItem> items = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : cart.getItems().entrySet()) {
            productRepository.findById(entry.getKey())
                    .ifPresent(product -> items.add(new PricedItem(product, entry.getValue())));
        }
        return items;
    }

    public PriceSummary getSummary(Cart cart) {
        Coupon coupon = cart.getCouponCode() == null
                ? null
                : couponRepository.findByCodeIgnoreCase(cart.getCouponCode()).orElse(null);
        return priceCalculator.calculate(getItems(cart), coupon);
    }

    private void setQuantity(Cart cart, Long productId, int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY_PER_ITEM) {
            throw new InvalidQuantityException(quantity, MAX_QUANTITY_PER_ITEM);
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Производ", productId));
        if (!product.isAvailable(quantity)) {
            throw new InsufficientStockException(product.getName(), product.getStock());
        }
        cart.setQuantity(productId, quantity);
    }
}
