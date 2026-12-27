package com.dinomarket.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграција со надворешно API преку сервис.
 *
 * <p>Само API-то на добавувачот е мокирано, со WireMock: вистински HTTP сервер на случајна порта што
 * враќа однапред подготвени одговори. Сè друго е вистинско:
 * HTTP → SupplierApiController → SupplierService → SupplierClient → (HTTP) WireMock, и назад до H2 базата.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:supplier;DB_CLOSE_DELAY=-1",
                "supplier.api.timeout=500ms",
                "supplier.mock.enabled=false"
        })
@DisplayName("Интеграција: надворешно API (WireMock) → сервис → база → продажба")
class SupplierIntegrationTest {

    @RegisterExtension
    static final WireMockExtension SUPPLIER = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    @DynamicPropertySource
    static void supplierUrl(DynamicPropertyRegistry registry) {
        registry.add("supplier.api.url", SUPPLIER::baseUrl);
    }

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private JdbcTemplate jdbc;

    private static final ObjectMapper JSON = new ObjectMapper();

    @BeforeEach
    void removeImportedProducts() {
        jdbc.update("delete from product where supplier_sku is not null");
    }

    // ---------------------------------------------------------------- помошни методи

    private static void supplierReturns(ResponseDefinitionBuilder response) {
        SUPPLIER.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get("/products").willReturn(response));
    }

    /** Истите производи што ги враќа и мокираното API во апликацијата. */
    private static void supplierReturnsSampleProducts() throws Exception {
        supplierReturns(okJson(new ClassPathResource("mock-supplier/products.json")
                .getContentAsString(StandardCharsets.UTF_8)));
    }

    private ResponseEntity<String> send(HttpMethod method, String path, String body, String cookie) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (cookie != null) {
            headers.add(HttpHeaders.COOKIE, cookie);
        }
        return rest.exchange(path, method, new HttpEntity<>(body, headers), String.class);
    }

    private JsonNode json(ResponseEntity<String> response) throws Exception {
        return JSON.readTree(response.getBody());
    }

    private int importedInDatabase() {
        return jdbc.queryForObject("select count(*) from product where supplier_sku is not null", Integer.class);
    }

    // ---------------------------------------------------------------- тестови

    @Test
    @DisplayName("GET /api/supplier/products ја враќа понудата, без запишување во базата")
    void offer() throws Exception {
        supplierReturnsSampleProducts();

        ResponseEntity<String> response = send(HttpMethod.GET, "/api/supplier/products", null, null);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(json(response).findValuesAsText("name")).hasSize(6).contains("Таблет Ptero Tab 10");
        assertThat(importedInDatabase()).isZero();
        SUPPLIER.verify(1, getRequestedFor(urlEqualTo("/products")));
    }

    @Test
    @DisplayName("Цел тек: увоз од добавувач → пребарување → кошничка → нарачка → намалена залиха")
    void importedProductCanBeSold() throws Exception {
        supplierReturnsSampleProducts();

        JsonNode result = json(send(HttpMethod.POST, "/api/supplier/import", null, null));
        assertThat(result.get("imported").size()).isEqualTo(6);
        assertThat(result.get("rejected").size()).isZero();

        JsonNode tablet = json(send(HttpMethod.GET, "/api/products?search=Ptero", null, null)).get(0);
        long id = tablet.get("id").asLong();
        assertThat(tablet.get("stock").asInt()).isEqualTo(12);
        assertThat(tablet.get("categoryName").asText()).isEqualTo("Електроника");

        ResponseEntity<String> added = send(HttpMethod.POST, "/api/cart/items",
                "{\"productId\": " + id + ", \"quantity\": 2}", null);
        String cookie = added.getHeaders().getFirst(HttpHeaders.SET_COOKIE).split(";", 2)[0];
        ResponseEntity<String> order = send(HttpMethod.POST, "/api/checkout", null, cookie);

        // 2 × 11.990 = 23.980 + 18% ДДВ 4.316,40, бесплатна достава
        assertThat(order.getStatusCode().value()).isEqualTo(201);
        assertThat(json(order).get("total").decimalValue()).isEqualByComparingTo("28296.40");
        assertThat(json(send(HttpMethod.GET, "/api/products/" + id, null, null)).get("stock").asInt()).isEqualTo(10);
    }

    @Test
    @DisplayName("Повторен увоз не прави дупликати")
    void importTwice() throws Exception {
        supplierReturnsSampleProducts();
        send(HttpMethod.POST, "/api/supplier/import", null, null);

        JsonNode second = json(send(HttpMethod.POST, "/api/supplier/import", null, null));

        assertThat(second.get("imported").size()).isZero();
        assertThat(second.get("skipped").size()).isEqualTo(6);
        assertThat(importedInDatabase()).isEqualTo(6);
    }

    static Stream<Arguments> supplierFailures() {
        return Stream.of(
                Arguments.of("статус 500", serverError()),
                Arguments.of("статус 404", notFound()),
                Arguments.of("невалиден JSON", okJson("{ ова не е JSON")),
                Arguments.of("прекината врска", aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)),
                Arguments.of("пребавен одговор (timeout)", okJson("[]").withFixedDelay(2000)));
    }

    @ParameterizedTest(name = "{0} → 502")
    @MethodSource("supplierFailures")
    @DisplayName("Проблем кај добавувачот → 502 Bad Gateway, а каталогот продолжува да работи")
    void supplierFailure(String name, ResponseDefinitionBuilder failure) throws Exception {
        supplierReturns(failure);

        ResponseEntity<String> response = send(HttpMethod.POST, "/api/supplier/import", null, null);

        assertThat(response.getStatusCode().value()).isEqualTo(502);
        assertThat(json(response).get("message").asText()).contains("Добавувачот моментално не е достапен");
        assertThat(importedInDatabase()).isZero();
        assertThat(send(HttpMethod.GET, "/api/products?search=USB-C", null, null).getStatusCode().value()).isEqualTo(200);
    }
}
