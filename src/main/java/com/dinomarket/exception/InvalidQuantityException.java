package com.dinomarket.exception;

public class InvalidQuantityException extends DinoMarketException {

    public InvalidQuantityException(int quantity, int max) {
        super("Невалидна количина: " + quantity + ". Дозволено е од 1 до " + max + ".");
    }
}
