package com.dinomarket.service;

import com.dinomarket.exception.EmptyCartException;
import com.dinomarket.exception.InsufficientStockException;
import com.dinomarket.exception.NotFoundException;
import com.dinomarket.model.Cart;
import com.dinomarket.model.CustomerOrder;
import com.dinomarket.model.OrderLine;
import com.dinomarket.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Завршување на нарачка: проверка на залиха, намалување на залиха, зачувување на нарачката
 * и празнење на кошничката. Сè е во една трансакција: ако нешто падне, залихата не се менува.
 */
@Service
public class CheckoutService {

    private final CartService cartService;
    private final OrderRepository orderRepository;

    public CheckoutService(CartService cartService, OrderRepository orderRepository) {
        this.cartService = cartService;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public CustomerOrder checkout(Cart cart) {
        if (cart.isEmpty()) {
            throw new EmptyCartException();
        }
        PriceSummary summary = cartService.getSummary(cart);
        if (summary.lines().isEmpty()) {
            throw new EmptyCartException();
        }

        // Прво провери ги сите ставки, па дури потоа намали залиха.
        for (LineCalculation line : summary.lines()) {
            if (!line.product().isAvailable(line.quantity())) {
                throw new InsufficientStockException(line.product().getName(), line.product().getStock());
            }
        }
        for (LineCalculation line : summary.lines()) {
            line.product().decreaseStock(line.quantity());
        }

        List<OrderLine> orderLines = summary.lines().stream()
                .map(l -> new OrderLine(l.product().getName(), l.quantity(), l.lineTotal()))
                .toList();

        CustomerOrder order = orderRepository.save(new CustomerOrder(
                orderLines,
                summary.appliedCoupon(),
                summary.subtotal(),
                summary.couponDiscount(),
                summary.vat(),
                summary.shipping(),
                summary.total()));

        cart.clear();
        return order;
    }

    @Transactional(readOnly = true)
    public CustomerOrder getOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Нарачка", id));
    }
}
