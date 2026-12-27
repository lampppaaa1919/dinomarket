package com.dinomarket.supplier;

import com.dinomarket.exception.SupplierUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;

/**
 * HTTP клиент за надворешното API на добавувачот: {@code GET {supplier.api.url}/products}.
 * Секој проблем (мрежа, timeout, статус 4xx/5xx, невалиден JSON) станува SupplierUnavailableException.
 */
@Component
public class SupplierClient {

    private static final ParameterizedTypeReference<List<SupplierProduct>> PRODUCT_LIST =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public SupplierClient(RestClient.Builder builder,
                          @Value("${supplier.api.url}") String url,
                          @Value("${supplier.api.timeout}") Duration timeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);
        this.restClient = builder.baseUrl(url).requestFactory(requestFactory).build();
    }

    public List<SupplierProduct> fetchProducts() {
        List<SupplierProduct> products;
        try {
            products = restClient.get().uri("/products").retrieve().body(PRODUCT_LIST);
        } catch (RestClientException e) {
            throw new SupplierUnavailableException(e);
        }
        return products == null ? List.of() : products;
    }
}
