package com.dinomarket.web.api;

import com.dinomarket.model.Cart;
import com.dinomarket.model.CustomerOrder;
import com.dinomarket.service.CartService;
import com.dinomarket.service.CheckoutService;
import com.dinomarket.web.CartSession;
import com.dinomarket.web.api.dto.ApiDtos.*;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

/**
 * REST API за кошничката и нарачките.
 * Кошничката се чува во сесијата (cookie JSESSIONID), иста како и во UI-то.
 * <pre>
 * GET    /api/cart                          - содржина и пресметка
 * POST   /api/cart/items                    - додавање {productId, quantity}
 * PATCH  /api/cart/items/{productId}        - нова количина {quantity}; 0 = отстрани
 * DELETE /api/cart/items/{productId}        - отстранување на ставка
 * DELETE /api/cart                          - празнење на кошничката
 * POST   /api/cart/coupon                   - купон {code}
 * DELETE /api/cart/coupon                   - отстранување на купон
 * POST   /api/checkout                      - нарачка → 201 Created
 * GET    /api/orders/{id}                   - детали за нарачка
 * </pre>
 * Секоја операција над кошничката ја враќа новата состојба на кошничката.
 */
@RestController
@RequestMapping("/api")
public class CartApiController {

    private final CartService cartService;
    private final CheckoutService checkoutService;

    public CartApiController(CartService cartService, CheckoutService checkoutService) {
        this.cartService = cartService;
        this.checkoutService = checkoutService;
    }

    @GetMapping("/cart")
    public CartDto getCart(HttpSession session) {
        return cartDto(CartSession.get(session));
    }

    @PostMapping("/cart/items")
    public CartDto addItem(@Valid @RequestBody AddItemRequest request, HttpSession session) {
        Cart cart = CartSession.get(session);
        cartService.addItem(cart, request.productId(), request.quantity());
        return cartDto(cart);
    }

    @PatchMapping("/cart/items/{productId}")
    public CartDto updateItem(@PathVariable Long productId,
                              @Valid @RequestBody UpdateQuantityRequest request,
                              HttpSession session) {
        Cart cart = CartSession.get(session);
        cartService.updateQuantity(cart, productId, request.quantity());
        return cartDto(cart);
    }

    @DeleteMapping("/cart/items/{productId}")
    public CartDto removeItem(@PathVariable Long productId, HttpSession session) {
        Cart cart = CartSession.get(session);
        cartService.removeItem(cart, productId);
        return cartDto(cart);
    }

    @DeleteMapping("/cart")
    public CartDto clearCart(HttpSession session) {
        Cart cart = CartSession.get(session);
        cart.clear();
        return cartDto(cart);
    }

    @PostMapping("/cart/coupon")
    public CartDto applyCoupon(@Valid @RequestBody CouponRequest request, HttpSession session) {
        Cart cart = CartSession.get(session);
        cartService.applyCoupon(cart, request.code());
        return cartDto(cart);
    }

    @DeleteMapping("/cart/coupon")
    public CartDto removeCoupon(HttpSession session) {
        Cart cart = CartSession.get(session);
        cartService.removeCoupon(cart);
        return cartDto(cart);
    }

    @PostMapping("/checkout")
    public ResponseEntity<OrderDto> checkout(HttpSession session) {
        CustomerOrder order = checkoutService.checkout(CartSession.get(session));
        return ResponseEntity
                .created(URI.create("/api/orders/" + order.getId()))
                .body(OrderDto.from(order));
    }

    @GetMapping("/orders/{id}")
    public OrderDto getOrder(@PathVariable Long id) {
        return OrderDto.from(checkoutService.getOrder(id));
    }

    private CartDto cartDto(Cart cart) {
        return CartDto.from(cartService.getSummary(cart));
    }
}
