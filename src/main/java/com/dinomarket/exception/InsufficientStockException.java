package com.dinomarket.exception;

public class InsufficientStockException extends DinoMarketException {

    private final int available;

    public InsufficientStockException(String productName, int available) {
        super("Нема доволно залиха за „" + productName + "“. Достапно: " + available);
        this.available = available;
    }

    public int getAvailable() {
        return available;
    }
}
