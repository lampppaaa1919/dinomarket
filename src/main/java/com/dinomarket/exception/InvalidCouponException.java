package com.dinomarket.exception;

public class InvalidCouponException extends DinoMarketException {

    public InvalidCouponException(String code) {
        super("Купонот „" + code + "“ не постои или не е активен.");
    }
}
