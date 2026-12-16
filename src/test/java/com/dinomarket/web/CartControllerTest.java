package com.dinomarket.web;

import com.dinomarket.exception.InsufficientStockException;
import com.dinomarket.exception.InvalidCouponException;
import com.dinomarket.exception.EmptyCartException;
import com.dinomarket.model.*;
import com.dinomarket.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * ⭐ Spring MVC Test (MockMvc) за UI контролерот (HTML страници).
 *
 * <p>Разлика од REST тестовите: тука проверуваме кој VIEW (шаблон) се враќа, што има во
 * MODEL-от, REDIRECT-и и FLASH пораки (Post/Redirect/Get шаблон).</p>
 *
 * <p>@Import ги додава бинoвите што Thymeleaf шаблоните ги користат (@money, @priceCalculator),
 * за да може страницата и навистина да се исцрта.</p>
 */
@WebMvcTest(CartController.class)
@Import({MoneyFormatter.class, PriceCalculator.class})
@DisplayName("UI: кошничка и нарачка (HTML)")
class CartControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PriceCalculator calculator;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private CheckoutService checkoutService;

    @MockitoBean
    private CatalogService catalogService;   // за менито во заглавјето (GlobalModelAttributes)

    @BeforeEach
    void setUp() {
        when(catalogService.getRootCategories()).thenReturn(List.of());
    }

    @Test
    @DisplayName("GET /cart → шаблон „cart“ со пресметка во моделот")
    void viewCart() throws Exception {
        Product charger = new Product("USB-C полнач", "", new BigDecimal("1490"), 40,
                ProductType.PRODUCT, VatRate.STANDARD, 0, null);
        ReflectionTestUtils.setField(charger, "id", 6L);
        PriceSummary summary = calculator.calculate(List.of(new PricedItem(charger, 2)), null);
        when(cartService.getSummary(any(Cart.class))).thenReturn(summary);

        mockMvc.perform(get("/cart"))
                .andExpect(status().isOk())
                .andExpect(view().name("cart"))
                .andExpect(model().attribute("summary", summary))
                .andExpect(model().attributeExists("cart", "menuCategories", "cartCount"))
                // Проверка на исцртаниот HTML
                .andExpect(content().string(containsString("USB-C полнач")))
                .andExpect(content().string(containsString("3.666,40 ден.")))
                .andExpect(content().string(containsString("data-testid=\"checkout-button\"")));
    }

    @Test
    @DisplayName("Празна кошничка → порака „Кошничката е празна“")
    void emptyCart() throws Exception {
        when(cartService.getSummary(any(Cart.class))).thenReturn(calculator.calculate(List.of(), null));

        mockMvc.perform(get("/cart"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-testid=\"empty-cart\"")));
    }

    @Test
    @DisplayName("POST /cart/add успешно → redirect:/cart со success порака")
    void addSuccess() throws Exception {
        mockMvc.perform(post("/cart/add").param("productId", "6").param("quantity", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attribute("success", "Производот е додаден во кошничката."));

        verify(cartService).addItem(any(Cart.class), eq(6L), eq(2));
    }

    @Test
    @DisplayName("POST /cart/add без количина → се користи 1 (default)")
    void addDefaultQuantity() throws Exception {
        mockMvc.perform(post("/cart/add").param("productId", "6"))
                .andExpect(redirectedUrl("/cart"));

        verify(cartService).addItem(any(Cart.class), eq(6L), eq(1));
    }

    @Test
    @DisplayName("POST /cart/add над залиха → назад на производот со error порака")
    void addInsufficientStock() throws Exception {
        doThrow(new InsufficientStockException("Лаптоп Dino Air 13", 2))
                .when(cartService).addItem(any(), eq(2L), eq(3));

        mockMvc.perform(post("/cart/add").param("productId", "2").param("quantity", "3"))
                .andExpect(redirectedUrl("/products/2"))
                .andExpect(flash().attribute("error", containsString("Достапно: 2")));
    }

    @Test
    @DisplayName("POST /cart/decrease/{id} → redirect:/cart")
    void decrease() throws Exception {
        mockMvc.perform(post("/cart/decrease/6"))
                .andExpect(redirectedUrl("/cart"));

        verify(cartService).decreaseItem(any(Cart.class), eq(6L));
    }

    @Test
    @DisplayName("POST /cart/coupon невалиден → error порака")
    void invalidCoupon() throws Exception {
        doThrow(new InvalidCouponException("SUMMER25")).when(cartService).applyCoupon(any(), eq("SUMMER25"));

        mockMvc.perform(post("/cart/coupon").param("code", "SUMMER25"))
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attribute("error", containsString("не е активен")));
    }

    @Test
    @DisplayName("POST /checkout успешно → redirect на потврдата за нарачка")
    void checkoutSuccess() throws Exception {
        CustomerOrder order = new CustomerOrder(List.of(), null, BigDecimal.ONE, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE);
        ReflectionTestUtils.setField(order, "id", 42L);
        when(checkoutService.checkout(any(Cart.class))).thenReturn(order);

        mockMvc.perform(post("/checkout"))
                .andExpect(redirectedUrl("/orders/42"));
    }

    @Test
    @DisplayName("POST /checkout со празна кошничка → назад со error порака")
    void checkoutEmpty() throws Exception {
        when(checkoutService.checkout(any(Cart.class))).thenThrow(new EmptyCartException());

        mockMvc.perform(post("/checkout"))
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attribute("error", "Кошничката е празна."));
    }
}
