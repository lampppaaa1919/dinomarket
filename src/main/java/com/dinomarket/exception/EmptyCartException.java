package com.dinomarket.exception;

public class EmptyCartException extends DinoMarketException {

    public EmptyCartException() {
        super("Кошничката е празна.");
    }
}
