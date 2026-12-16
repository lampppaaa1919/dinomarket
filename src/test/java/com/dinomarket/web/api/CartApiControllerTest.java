package com.dinomarket.web.api;

import com.dinomarket.exception.*;
import com.dinomarket.model.*;
import com.dinomarket.service.*;
import com.dinomarket.web.CartSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * ⭐ Spring MVC Test (MockMvc) за REST API-то на кошничката.
 *
 * <p>@WebMvcTest го стартува САМО веб-слојот (контролер + ApiExceptionHandler + JSON конверзија),
 * без база и без вистински сервиси. Сервисите се заменети со Mockito mock (@MockitoBean).
 * MockMvc праќа „лажни“ HTTP барања без вистински сервер, па тестовите се брзи.</p>
 *
 * <p>Што тестираме: URL мапирање, HTTP статус кодови, JSON тело, валидација на влезот
 * (@Valid) и претворање на исклучоци во одговори.</p>
 */
@WebMvcTest(CartApiController.class)
@DisplayName("REST API: /api/cart и /api/checkout")
class CartApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private CheckoutService checkoutService;

    /** Потребен за GlobalModelAttributes (@ControllerAdvice), кој @WebMvcTest го вчитува. */
    @MockitoBean
    private CatalogService catalogService;

    private final PriceCalculator calculator = new PriceCalculator();

    @BeforeEach
    void setUp() {
        // Кошничка со 2 × полнач (1490), без купон → вкупно 3666,40
        Product charger = new Product("USB-C полнач", "", new BigDecimal("1490"), 40,
                ProductType.PRODUCT, VatRate.STANDARD, 0, null);
        PriceSummary summary = calculator.calculate(List.of(new PricedItem(charger, 2)), null);
        when(cartService.getSummary(any(Cart.class))).thenReturn(summary);
    }

    // ---------- GET ----------

    @Test
    @DisplayName("GET /api/cart → 200 и JSON со пресметката")
    void getCart() throws Exception {
        mockMvc.perform(get("/api/cart"))
                .andDo(print())                                   // го печати барањето/одговорот во конзолата
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("USB-C полнач"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.totalQuantity").value(2))
                .andExpect(jsonPath("$.subtotal").value(2980.0))
                .andExpect(jsonPath("$.vat").value(536.4))
                .andExpect(jsonPath("$.shipping").value(150.0))
                .andExpect(jsonPath("$.total").value(3666.4))
                .andExpect(jsonPath("$.coupon").isEmpty());
    }

    // ---------- POST /api/cart/items ----------

    @Test
    @DisplayName("POST /api/cart/items → 200 и сервисот е повикан со точните параметри")
    void addItem() throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId": 6, "quantity": 2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(2));

        verify(cartService).addItem(any(Cart.class), eq(6L), eq(2));
    }

    @Test
    @DisplayName("Кошничката се чува во сесијата")
    void cartIsStoredInSession() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/cart/items").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\": 6, \"quantity\": 1}"))
                .andExpect(status().isOk());

        assertThat(session.getAttribute(CartSession.ATTRIBUTE)).isInstanceOf(Cart.class);
    }

    @Test
    @DisplayName("Количина 0 → 400 (валидација), сервисот НЕ се повикува")
    void rejectsZeroQuantity() throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\": 6, \"quantity\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("најмалку 1")))
                .andExpect(jsonPath("$.path").value("/api/cart/items"));

        verify(cartService, never()).addItem(any(), anyLong(), anyInt());
    }

    @Test
    @DisplayName("Количина 100 → 400")
    void rejectsTooLargeQuantity() throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\": 6, \"quantity\": 100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("најмногу 99")));
    }

    @Test
    @DisplayName("Без productId → 400")
    void rejectsMissingProductId() throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("productId")));
    }

    @Test
    @DisplayName("Невалиден JSON → 400")
    void rejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Невалидно барање")));
    }

    @Test
    @DisplayName("Нема доволно залиха → 409 Conflict")
    void insufficientStock() throws Exception {
        doThrow(new InsufficientStockException("Лаптоп Dino Air 13", 2))
                .when(cartService).addItem(any(), eq(2L), eq(3));

        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\": 2, \"quantity\": 3}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(containsString("Достапно: 2")));
    }

    @Test
    @DisplayName("Непостоечки производ → 404 Not Found")
    void unknownProduct() throws Exception {
        doThrow(new NotFoundException("Производ", 999L))
                .when(cartService).addItem(any(), eq(999L), anyInt());

        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\": 999, \"quantity\": 1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("не постои")));
    }

    // ---------- PATCH / DELETE ----------

    @Test
    @DisplayName("PATCH /api/cart/items/{id} → ја менува количината")
    void updateQuantity() throws Exception {
        mockMvc.perform(patch("/api/cart/items/6")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 5}"))
                .andExpect(status().isOk());

        verify(cartService).updateQuantity(any(Cart.class), eq(6L), eq(5));
    }

    @Test
    @DisplayName("PATCH со негативна количина → 400")
    void updateNegative() throws Exception {
        mockMvc.perform(patch("/api/cart/items/6")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": -1}"))
                .andExpect(status().isBadRequest());

        verify(cartService, never()).updateQuantity(any(), anyLong(), anyInt());
    }

    @Test
    @DisplayName("Невалидно id во патеката (текст) → 400")
    void invalidPathId() throws Exception {
        mockMvc.perform(delete("/api/cart/items/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("DELETE /api/cart/items/{id} → ја отстранува ставката")
    void removeItem() throws Exception {
        mockMvc.perform(delete("/api/cart/items/6"))
                .andExpect(status().isOk());

        verify(cartService).removeItem(any(Cart.class), eq(6L));
    }

    // ---------- Купони ----------

    @Test
    @DisplayName("POST /api/cart/coupon → го применува купонот")
    void applyCoupon() throws Exception {
        mockMvc.perform(post("/api/cart/coupon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"DINO10\"}"))
                .andExpect(status().isOk());

        verify(cartService).applyCoupon(any(Cart.class), eq("DINO10"));
    }

    @Test
    @DisplayName("Неактивен купон → 400")
    void invalidCoupon() throws Exception {
        doThrow(new InvalidCouponException("SUMMER25")).when(cartService).applyCoupon(any(), eq("SUMMER25"));

        mockMvc.perform(post("/api/cart/coupon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"SUMMER25\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("SUMMER25")));
    }

    @Test
    @DisplayName("Празен код на купон → 400 (валидација)")
    void blankCoupon() throws Exception {
        mockMvc.perform(post("/api/cart/coupon")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("задолжителен")));

        verify(cartService, never()).applyCoupon(any(), any());
    }

    // ---------- Нарачка ----------

    @Test
    @DisplayName("POST /api/checkout → 201 Created со Location header")
    void checkout() throws Exception {
        CustomerOrder order = new CustomerOrder(
                List.of(new OrderLine("USB-C полнач", 2, new BigDecimal("2980.00"))), null,
                new BigDecimal("2980.00"), BigDecimal.ZERO, new BigDecimal("536.40"),
                new BigDecimal("150.00"), new BigDecimal("3666.40"));
        ReflectionTestUtils.setField(order, "id", 42L);   // id обично го доделува базата
        when(checkoutService.checkout(any(Cart.class))).thenReturn(order);

        mockMvc.perform(post("/api/checkout"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/orders/42"))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.lines[0].productName").value("USB-C полнач"))
                .andExpect(jsonPath("$.total").value(3666.4));
    }

    @Test
    @DisplayName("Нарачка со празна кошничка → 400")
    void checkoutEmptyCart() throws Exception {
        when(checkoutService.checkout(any(Cart.class))).thenThrow(new EmptyCartException());

        mockMvc.perform(post("/api/checkout"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Кошничката е празна."));
    }

    @Test
    @DisplayName("Непостоечка нарачка → 404")
    void unknownOrder() throws Exception {
        when(checkoutService.getOrder(5L)).thenThrow(new NotFoundException("Нарачка", 5L));

        mockMvc.perform(get("/api/orders/5"))
                .andExpect(status().isNotFound());
    }
}
