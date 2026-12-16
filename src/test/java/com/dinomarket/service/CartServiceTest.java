package com.dinomarket.service;

import com.dinomarket.exception.InsufficientStockException;
import com.dinomarket.exception.InvalidCouponException;
import com.dinomarket.exception.InvalidQuantityException;
import com.dinomarket.exception.NotFoundException;
import com.dinomarket.model.*;
import com.dinomarket.repository.CouponRepository;
import com.dinomarket.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Unit тестови за CartService.
 * Репозиториумите се заменети со Mockito mock објекти, па не е потребна база.
 * PriceCalculator е вистински, бидејќи нема зависности.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CartService: операции над кошничката")
class CartServiceTest {

    private static final long LAPTOP_ID = 1L;     // залиха 5
    private static final long SERVICE_ID = 2L;    // услуга, без залиха

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CouponRepository couponRepository;

    private CartService cartService;
    private Cart cart;
    private Product laptop;
    private Product repairService;

    @BeforeEach
    void setUp() {
        cartService = new CartService(productRepository, couponRepository, new PriceCalculator());
        cart = new Cart();
        laptop = new Product("Лаптоп", "", new BigDecimal("50000"), 5,
                ProductType.PRODUCT, VatRate.STANDARD, 0, null);
        repairService = new Product("Поправка", "", new BigDecimal("1500"), 0,
                ProductType.SERVICE, VatRate.STANDARD, 0, null);
    }

    private void laptopExists() {
        when(productRepository.findById(LAPTOP_ID)).thenReturn(Optional.of(laptop));
    }

    // =====================================================================
    @Nested
    @DisplayName("Додавање")
    class AddItem {

        @Test
        @DisplayName("Додава производ со дадената количина")
        void addsItem() {
            laptopExists();
            cartService.addItem(cart, LAPTOP_ID, 2);
            assertThat(cart.getQuantity(LAPTOP_ID)).isEqualTo(2);
        }

        @Test
        @DisplayName("Повторно додавање ги собира количините")
        void accumulatesQuantity() {
            laptopExists();
            cartService.addItem(cart, LAPTOP_ID, 2);
            cartService.addItem(cart, LAPTOP_ID, 3);
            assertThat(cart.getQuantity(LAPTOP_ID)).isEqualTo(5);
        }

        @Test
        @DisplayName("Точно колку залихата е дозволено (граничен случај)")
        void allowsExactStock() {
            laptopExists();
            cartService.addItem(cart, LAPTOP_ID, 5);
            assertThat(cart.getQuantity(LAPTOP_ID)).isEqualTo(5);
        }

        @Test
        @DisplayName("Над залихата → InsufficientStockException, кошничката не се менува")
        void rejectsOverStock() {
            laptopExists();
            cartService.addItem(cart, LAPTOP_ID, 4);

            assertThatThrownBy(() -> cartService.addItem(cart, LAPTOP_ID, 2))   // 4 + 2 = 6 > 5
                    .isInstanceOf(InsufficientStockException.class)
                    .hasMessageContaining("Достапно: 5");
            assertThat(cart.getQuantity(LAPTOP_ID)).isEqualTo(4);
        }

        @Test
        @DisplayName("Услугите немаат ограничување на залиха")
        void servicesHaveNoStockLimit() {
            when(productRepository.findById(SERVICE_ID)).thenReturn(Optional.of(repairService));
            cartService.addItem(cart, SERVICE_ID, 50);
            assertThat(cart.getQuantity(SERVICE_ID)).isEqualTo(50);
        }

        @ParameterizedTest(name = "количина {0} → InvalidQuantityException")
        @ValueSource(ints = {0, -1, 100, 1000})
        @DisplayName("Невалидна количина се одбива ПРЕД да се пристапи до базата")
        void rejectsInvalidQuantity(int quantity) {
            assertThatThrownBy(() -> cartService.addItem(cart, LAPTOP_ID, quantity))
                    .isInstanceOf(InvalidQuantityException.class);

            // Mockito verify: репозиториумот воопшто не е повикан
            verify(productRepository, never()).findById(anyLong());
            assertThat(cart.isEmpty()).isTrue();
        }

        @Test
        @DisplayName("Збирот на количини не смее да надмине 99")
        void rejectsAccumulatedOverMax() {
            when(productRepository.findById(SERVICE_ID)).thenReturn(Optional.of(repairService));
            cartService.addItem(cart, SERVICE_ID, 60);

            assertThatThrownBy(() -> cartService.addItem(cart, SERVICE_ID, 40))   // 100
                    .isInstanceOf(InvalidQuantityException.class);
            assertThat(cart.getQuantity(SERVICE_ID)).isEqualTo(60);
        }

        @Test
        @DisplayName("Непостоечки производ → NotFoundException")
        void rejectsUnknownProduct() {
            when(productRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> cartService.addItem(cart, 99L, 1))
                    .isInstanceOf(NotFoundException.class);
            assertThat(cart.isEmpty()).isTrue();
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Менување и отстранување")
    class UpdateAndRemove {

        @Test
        @DisplayName("updateQuantity поставува точна количина")
        void updatesQuantity() {
            laptopExists();
            cartService.addItem(cart, LAPTOP_ID, 1);
            cartService.updateQuantity(cart, LAPTOP_ID, 3);
            assertThat(cart.getQuantity(LAPTOP_ID)).isEqualTo(3);
        }

        @Test
        @DisplayName("updateQuantity на 0 го отстранува производот без пристап до базата")
        void updateToZeroRemoves() {
            cart.setQuantity(LAPTOP_ID, 2);
            cartService.updateQuantity(cart, LAPTOP_ID, 0);

            assertThat(cart.contains(LAPTOP_ID)).isFalse();
            verifyNoInteractions(productRepository);
        }

        @Test
        @DisplayName("updateQuantity над залихата → грешка, старата количина останува")
        void updateOverStock() {
            laptopExists();
            cart.setQuantity(LAPTOP_ID, 2);

            assertThatThrownBy(() -> cartService.updateQuantity(cart, LAPTOP_ID, 6))
                    .isInstanceOf(InsufficientStockException.class);
            assertThat(cart.getQuantity(LAPTOP_ID)).isEqualTo(2);
        }

        @Test
        @DisplayName("decreaseItem намалува за 1")
        void decreases() {
            cart.setQuantity(LAPTOP_ID, 3);
            cartService.decreaseItem(cart, LAPTOP_ID);
            assertThat(cart.getQuantity(LAPTOP_ID)).isEqualTo(2);
        }

        @Test
        @DisplayName("decreaseItem од 1 го отстранува производот")
        void decreaseToZeroRemoves() {
            cart.setQuantity(LAPTOP_ID, 1);
            cartService.decreaseItem(cart, LAPTOP_ID);
            assertThat(cart.contains(LAPTOP_ID)).isFalse();
        }

        @Test
        @DisplayName("removeItem го отстранува производот")
        void removes() {
            cart.setQuantity(LAPTOP_ID, 4);
            cartService.removeItem(cart, LAPTOP_ID);
            assertThat(cart.isEmpty()).isTrue();
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Купони")
    class Coupons {

        @Test
        @DisplayName("Купонот се прифаќа без разлика на големи/мали букви")
        void caseInsensitive() {
            when(couponRepository.findByCodeIgnoreCase("dino10"))
                    .thenReturn(Optional.of(new Coupon("DINO10", 10, new BigDecimal("1000"), true)));

            cartService.applyCoupon(cart, "dino10");
            assertThat(cart.getCouponCode()).isEqualTo("DINO10");
        }

        @Test
        @DisplayName("Празните места околу кодот се игнорираат")
        void trimsCode() {
            when(couponRepository.findByCodeIgnoreCase("DINO10"))
                    .thenReturn(Optional.of(new Coupon("DINO10", 10, BigDecimal.ZERO, true)));

            cartService.applyCoupon(cart, "  DINO10  ");
            assertThat(cart.getCouponCode()).isEqualTo("DINO10");
        }

        @Test
        @DisplayName("Неактивен купон → InvalidCouponException")
        void rejectsInactive() {
            when(couponRepository.findByCodeIgnoreCase("SUMMER25"))
                    .thenReturn(Optional.of(new Coupon("SUMMER25", 25, BigDecimal.ZERO, false)));

            assertThatThrownBy(() -> cartService.applyCoupon(cart, "SUMMER25"))
                    .isInstanceOf(InvalidCouponException.class)
                    .hasMessageContaining("SUMMER25");
            assertThat(cart.getCouponCode()).isNull();
        }

        @Test
        @DisplayName("Непостоечки купон → InvalidCouponException")
        void rejectsUnknown() {
            when(couponRepository.findByCodeIgnoreCase("NEMA")).thenReturn(Optional.empty());
            assertThatThrownBy(() -> cartService.applyCoupon(cart, "NEMA"))
                    .isInstanceOf(InvalidCouponException.class);
        }

        @ParameterizedTest(name = "код „{0}“")
        @ValueSource(strings = {"", "   "})
        @DisplayName("Празен код се одбива без пристап до базата")
        void rejectsBlank(String code) {
            assertThatThrownBy(() -> cartService.applyCoupon(cart, code))
                    .isInstanceOf(InvalidCouponException.class);
            verifyNoInteractions(couponRepository);
        }

        @Test
        @DisplayName("removeCoupon го брише купонот")
        void removesCoupon() {
            cart.setCouponCode("DINO10");
            cartService.removeCoupon(cart);
            assertThat(cart.getCouponCode()).isNull();
        }
    }

    // =====================================================================
    @Nested
    @DisplayName("Пресметка (getSummary)")
    class Summary {

        @Test
        @DisplayName("Производ избришан од базата се прескокнува")
        void skipsDeletedProducts() {
            laptopExists();
            when(productRepository.findById(77L)).thenReturn(Optional.empty());
            cart.setQuantity(LAPTOP_ID, 1);
            cart.setQuantity(77L, 3);

            PriceSummary summary = cartService.getSummary(cart);
            assertThat(summary.lines()).hasSize(1);
            assertThat(summary.subtotal()).isEqualByComparingTo("50000.00");
        }

        @Test
        @DisplayName("Без купон, репозиториумот за купони не се повикува")
        void noCouponNoLookup() {
            laptopExists();
            cart.setQuantity(LAPTOP_ID, 1);

            cartService.getSummary(cart);
            verify(couponRepository, never()).findByCodeIgnoreCase(any());
        }

        @Test
        @DisplayName("Купонот од кошничката се применува во пресметката")
        void usesCartCoupon() {
            laptopExists();
            when(couponRepository.findByCodeIgnoreCase("DINO10"))
                    .thenReturn(Optional.of(new Coupon("DINO10", 10, new BigDecimal("1000"), true)));
            cart.setQuantity(LAPTOP_ID, 1);
            cart.setCouponCode("DINO10");

            PriceSummary summary = cartService.getSummary(cart);
            assertThat(summary.couponDiscount()).isEqualByComparingTo("5000.00");
            assertThat(summary.appliedCoupon()).isEqualTo("DINO10");
        }

        @Test
        @DisplayName("Цените секогаш се читаат свежи од базата")
        void readsFreshPrices() {
            laptopExists();
            cart.setQuantity(LAPTOP_ID, 1);
            cartService.getSummary(cart);
            cartService.getSummary(cart);

            verify(productRepository, times(2)).findById(LAPTOP_ID);
        }
    }
}
