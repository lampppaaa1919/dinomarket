package com.dinomarket.service;

import com.dinomarket.exception.EmptyCartException;
import com.dinomarket.exception.InsufficientStockException;
import com.dinomarket.exception.NotFoundException;
import com.dinomarket.model.*;
import com.dinomarket.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit тестови за CheckoutService (завршување на нарачка) со JUnit 5 + Mockito.
 * CartService и OrderRepository се mock објекти; PriceCalculator е вистински.
 *
 * <p>Најважно својство: нарачката е „сè или ништо“ — ако една ставка нема залиха,
 * залихата на ниедна ставка не смее да се промени и нарачка не се зачувува.</p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CheckoutService: завршување на нарачка")
class CheckoutServiceTest {

    @Mock
    private CartService cartService;

    @Mock
    private OrderRepository orderRepository;

    private CheckoutService checkoutService;
    private final PriceCalculator calculator = new PriceCalculator();
    private Cart cart;

    @BeforeEach
    void setUp() {
        checkoutService = new CheckoutService(cartService, orderRepository);
        cart = new Cart();
    }

    private static Product product(String name, String price, int stock) {
        return new Product(name, "", new BigDecimal(price), stock, ProductType.PRODUCT, VatRate.STANDARD, 0, null);
    }

    private static Product service(String name, String price) {
        return new Product(name, "", new BigDecimal(price), 0, ProductType.SERVICE, VatRate.STANDARD, 0, null);
    }

    /** CartService.getSummary враќа пресметка за дадените ставки; кошничката не е празна. */
    private void cartContains(Coupon coupon, PricedItem... items) {
        cart.setQuantity(1L, 1);
        when(cartService.getSummary(cart)).thenReturn(calculator.calculate(List.of(items), coupon));
    }

    private void orderRepositoryReturnsSavedOrder() {
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Празна кошничка → EmptyCartException, ништо не се повикува")
    void emptyCart() {
        assertThatThrownBy(() -> checkoutService.checkout(cart))
                .isInstanceOf(EmptyCartException.class);

        verifyNoInteractions(cartService, orderRepository);
    }

    @Test
    @DisplayName("Кошничка со само избришани производи → EmptyCartException")
    void cartWithOnlyDeletedProducts() {
        cartContains(null); // во кошничката има id, но производот веќе не постои → нема ставки

        assertThatThrownBy(() -> checkoutService.checkout(cart))
                .isInstanceOf(EmptyCartException.class);
        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Успешна нарачка: залихата се намалува, нарачката се зачувува, кошничката се празни")
    void successfulCheckout() {
        Product laptop = product("Лаптоп", "50000", 5);
        cartContains(null, new PricedItem(laptop, 2));
        orderRepositoryReturnsSavedOrder();

        CustomerOrder order = checkoutService.checkout(cart);

        assertThat(laptop.getStock()).isEqualTo(3);
        assertThat(cart.isEmpty()).isTrue();
        assertThat(order.getTotal()).isEqualByComparingTo("118000.00"); // 100.000 + 18% ДДВ, бесплатна достава

        // ArgumentCaptor: што точно е предадено на save()
        ArgumentCaptor<CustomerOrder> saved = ArgumentCaptor.forClass(CustomerOrder.class);
        verify(orderRepository, times(1)).save(saved.capture());
        assertThat(saved.getValue().getLines())
                .singleElement()
                .satisfies(line -> {
                    assertThat(line.getProductName()).isEqualTo("Лаптоп");
                    assertThat(line.getQuantity()).isEqualTo(2);
                    assertThat(line.getLineTotal()).isEqualByComparingTo("100000.00");
                });
    }

    @Test
    @DisplayName("Точно колку залихата: залихата паѓа на 0")
    void checkoutExactStock() {
        Product laptop = product("Лаптоп", "50000", 2);
        cartContains(null, new PricedItem(laptop, 2));
        orderRepositoryReturnsSavedOrder();

        checkoutService.checkout(cart);
        assertThat(laptop.getStock()).isZero();
        assertThat(laptop.isInStock()).isFalse();
    }

    @Test
    @DisplayName("Залихата се намалила откако производот е додаден → InsufficientStockException")
    void stockChangedSinceAddedToCart() {
        Product laptop = product("Лаптоп", "50000", 1); // некој друг го купил меѓувремено
        cartContains(null, new PricedItem(laptop, 2));

        assertThatThrownBy(() -> checkoutService.checkout(cart))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Достапно: 1");

        assertThat(laptop.getStock()).isEqualTo(1);
        assertThat(cart.isEmpty()).isFalse();
        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Сè или ништо: ако втората ставка нема залиха, залихата на првата НЕ се менува")
    void allOrNothing() {
        Product mouse = product("Глушец", "790", 10);
        Product laptop = product("Лаптоп", "50000", 1);
        cartContains(null, new PricedItem(mouse, 3), new PricedItem(laptop, 2));

        assertThatThrownBy(() -> checkoutService.checkout(cart))
                .isInstanceOf(InsufficientStockException.class);

        assertThat(mouse.getStock()).isEqualTo(10);
        assertThat(laptop.getStock()).isEqualTo(1);
        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Услугите немаат залиха и не се менуваат при нарачка")
    void servicesDoNotChangeStock() {
        Product repair = service("Поправка", "1500");
        cartContains(null, new PricedItem(repair, 5));
        orderRepositoryReturnsSavedOrder();

        CustomerOrder order = checkoutService.checkout(cart);

        assertThat(repair.getStock()).isZero();
        assertThat(order.getShipping()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Применетиот купон се запишува во нарачката")
    void couponIsStoredInOrder() {
        Product laptop = product("Лаптоп", "50000", 5);
        cartContains(new Coupon("DINO10", 10, new BigDecimal("1000"), true), new PricedItem(laptop, 1));
        orderRepositoryReturnsSavedOrder();

        CustomerOrder order = checkoutService.checkout(cart);

        assertThat(order.getCouponCode()).isEqualTo("DINO10");
        assertThat(order.getDiscount()).isEqualByComparingTo("5000.00");
    }

    @Test
    @DisplayName("Непостоечка нарачка → NotFoundException")
    void unknownOrder() {
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checkoutService.getOrder(99L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("99");
    }
}
