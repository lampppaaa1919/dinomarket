package com.dinomarket.exception;

/** Надворешното API на добавувачот не одговара или враќа грешка → HTTP 502. */
public class SupplierUnavailableException extends DinoMarketException {

    public SupplierUnavailableException(Throwable cause) {
        super("Добавувачот моментално не е достапен. Обидете се подоцна.");
        initCause(cause);
    }
}
