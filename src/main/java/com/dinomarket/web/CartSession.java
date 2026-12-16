package com.dinomarket.web;

import com.dinomarket.model.Cart;
import jakarta.servlet.http.HttpSession;

/** Ја чита (или креира) кошничката од HTTP сесијата. */
public final class CartSession {

    public static final String ATTRIBUTE = "cart";

    private CartSession() {
    }

    public static Cart get(HttpSession session) {
        Cart cart = (Cart) session.getAttribute(ATTRIBUTE);
        if (cart == null) {
            cart = new Cart();
            session.setAttribute(ATTRIBUTE, cart);
        }
        return cart;
    }
}
