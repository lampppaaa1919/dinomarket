package com.dinomarket.supplier;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Мокирано API на добавувачот, за апликацијата да работи без вистински надворешен сервер.
 * Ги враќа производите од {@code resources/mock-supplier/products.json}.
 * SupplierClient го повикува преку HTTP, исто како вистинско API. Се исклучува со supplier.mock.enabled=false.
 */
@RestController
@RequestMapping("/mock-supplier")
@ConditionalOnProperty(name = "supplier.mock.enabled", havingValue = "true")
public class MockSupplierController {

    @GetMapping(value = "/products", produces = MediaType.APPLICATION_JSON_VALUE)
    public Resource products() {
        return new ClassPathResource("mock-supplier/products.json");
    }
}
