package com.dinomarket.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Производ, категорија или нарачка што не постои → HTTP 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class NotFoundException extends DinoMarketException {

    public NotFoundException(String what, Long id) {
        super(what + " со id " + id + " не постои.");
    }
}
