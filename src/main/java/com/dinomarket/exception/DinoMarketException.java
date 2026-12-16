package com.dinomarket.exception;

/** Основна класа за бизнис грешки. Пораката е на македонски и се прикажува на корисникот. */
public class DinoMarketException extends RuntimeException {

    public DinoMarketException(String message) {
        super(message);
    }
}
