package com.dinomarket.web;

import com.dinomarket.exception.DinoMarketException;
import com.dinomarket.exception.NotFoundException;
import com.dinomarket.model.Cart;
import com.dinomarket.model.CustomerOrder;
import com.dinomarket.service.CartService;
import com.dinomarket.service.CheckoutService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Кошничка и нарачка.
 * По секоја POST акција се прави redirect (Post/Redirect/Get), а пораката оди како flash атрибут:
 * „success“ за успех, „error“ за грешка.
 */
@Controller
public class CartController {

    private final CartService cartService;
    private final CheckoutService checkoutService;

    public CartController(CartService cartService, CheckoutService checkoutService) {
        this.cartService = cartService;
        this.checkoutService = checkoutService;
    }

    @GetMapping("/cart")
    public String viewCart(HttpSession session, Model model) {
        Cart cart = CartSession.get(session);
        model.addAttribute("cart", cart);
        model.addAttribute("summary", cartService.getSummary(cart));
        model.addAttribute("maxQuantity", CartService.MAX_QUANTITY_PER_ITEM);
        return "cart";
    }

    @PostMapping("/cart/add")
    public String add(@RequestParam Long productId,
                      @RequestParam(defaultValue = "1") int quantity,
                      HttpSession session,
                      RedirectAttributes redirect) {
        try {
            cartService.addItem(CartSession.get(session), productId, quantity);
            redirect.addFlashAttribute("success", "Производот е додаден во кошничката.");
            return "redirect:/cart";
        } catch (NotFoundException e) {
            throw e;
        } catch (DinoMarketException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/products/" + productId;
        }
    }

    @PostMapping("/cart/update")
    public String update(@RequestParam Long productId,
                         @RequestParam int quantity,
                         HttpSession session,
                         RedirectAttributes redirect) {
        return cartAction(redirect, "Количината е променета.",
                () -> cartService.updateQuantity(CartSession.get(session), productId, quantity));
    }

    @PostMapping("/cart/increase/{productId}")
    public String increase(@PathVariable Long productId, HttpSession session, RedirectAttributes redirect) {
        return cartAction(redirect, null,
                () -> cartService.addItem(CartSession.get(session), productId, 1));
    }

    @PostMapping("/cart/decrease/{productId}")
    public String decrease(@PathVariable Long productId, HttpSession session, RedirectAttributes redirect) {
        return cartAction(redirect, null,
                () -> cartService.decreaseItem(CartSession.get(session), productId));
    }

    @PostMapping("/cart/remove/{productId}")
    public String remove(@PathVariable Long productId, HttpSession session, RedirectAttributes redirect) {
        return cartAction(redirect, "Производот е отстранет од кошничката.",
                () -> cartService.removeItem(CartSession.get(session), productId));
    }

    @PostMapping("/cart/coupon")
    public String applyCoupon(@RequestParam String code, HttpSession session, RedirectAttributes redirect) {
        return cartAction(redirect, "Купонот е додаден.",
                () -> cartService.applyCoupon(CartSession.get(session), code));
    }

    @PostMapping("/cart/coupon/remove")
    public String removeCoupon(HttpSession session, RedirectAttributes redirect) {
        return cartAction(redirect, "Купонот е отстранет.",
                () -> cartService.removeCoupon(CartSession.get(session)));
    }

    @PostMapping("/checkout")
    public String checkout(HttpSession session, RedirectAttributes redirect) {
        try {
            CustomerOrder order = checkoutService.checkout(CartSession.get(session));
            return "redirect:/orders/" + order.getId();
        } catch (DinoMarketException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/cart";
        }
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable Long id, Model model) {
        model.addAttribute("order", checkoutService.getOrder(id));
        return "order";
    }

    private String cartAction(RedirectAttributes redirect, String successMessage, Runnable action) {
        try {
            action.run();
            if (successMessage != null) {
                redirect.addFlashAttribute("success", successMessage);
            }
        } catch (DinoMarketException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cart";
    }
}
