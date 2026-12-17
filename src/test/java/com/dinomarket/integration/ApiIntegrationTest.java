package com.dinomarket.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Интеграциски тестови во целосна (интегрирана) околина.
 *
 * <p>За разлика од CartApiControllerTest (MockMvc + mock сервиси), тука ништо не е заменето:
 * се стартува цела Spring Boot апликација на вистински Tomcat сервер на случајна порта,
 * со вистинските контролери, сервиси, репозиториуми и H2 база (полна со почетните податоци
 * од DataSeeder). Тестовите праќаат вистински HTTP барања (TestRestTemplate) и го чуваат
 * cookie-то JSESSIONID како прелистувач, па сесијата и кошничката се вистински.</p>
 *
 * <p>Секое барање поминува низ: HTTP → контролер → сервис → репозиториум → база → назад.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // посебна база само за овие тестови, за да не се меша со другите Spring тестови
        properties = "spring.datasource.url=jdbc:h2:mem:integration;DB_CLOSE_DELAY=-1")
@DisplayName("Интеграција: API → сервис → база (вистински сервер)")
class ApiIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    private static final ObjectMapper JSON = new ObjectMapper();

    // ---------------------------------------------------------------- помошни класи

    /** Одговор од серверот: статус, тело како текст/JSON, заглавја. */
    record Response(int status, String text, HttpHeaders headers) {
        JsonNode json() {
            try {
                return JSON.readTree(text);
            } catch (Exception e) {
                throw new AssertionError("Одговорот не е JSON: " + text, e);
            }
        }
    }

    /** Еден корисник: како прелистувач, го памети cookie-то JSESSIONID меѓу барањата. */
    class Client {
        private String sessionCookie;

        Response get(String path) {
            return send(HttpMethod.GET, path, null);
        }

        Response post(String path, String jsonBody) {
            return send(HttpMethod.POST, path, jsonBody);
        }

        Response patch(String path, String jsonBody) {
            return send(HttpMethod.PATCH, path, jsonBody);
        }

        Response delete(String path) {
            return send(HttpMethod.DELETE, path, null);
        }

        private Response send(HttpMethod method, String path, String body) {
            HttpHeaders headers = new HttpHeaders();
            if (body != null) {
                headers.setContentType(MediaType.APPLICATION_JSON);
            }
            if (sessionCookie != null) {
                headers.add(HttpHeaders.COOKIE, sessionCookie);
            }
            ResponseEntity<byte[]> response = rest.exchange(path, method, new HttpEntity<>(body, headers), byte[].class);

            List<String> setCookies = response.getHeaders().get(HttpHeaders.SET_COOKIE);
            for (String cookie : setCookies == null ? List.<String>of() : setCookies) {
                if (cookie.startsWith("JSESSIONID=")) {
                    sessionCookie = cookie.split(";", 2)[0];
                }
            }
            String text = response.getBody() == null ? "" : new String(response.getBody(), StandardCharsets.UTF_8);
            return new Response(response.getStatusCode().value(), text, response.getHeaders());
        }

        // кратенки за API-то
        long productId(String search) {
            JsonNode found = get("/api/products?search=" + search).json();
            assertThat(found.size()).as("пребарување „%s“", search).isGreaterThan(0);
            return found.get(0).get("id").asLong();
        }

        int stock(long productId) {
            return get("/api/products/" + productId).json().get("stock").asInt();
        }

        Response addToCart(long productId, int quantity) {
            return post("/api/cart/items", "{\"productId\": " + productId + ", \"quantity\": " + quantity + "}");
        }

        Response applyCoupon(String code) {
            return post("/api/cart/coupon", "{\"code\": \"" + code + "\"}");
        }
    }

    // ---------------------------------------------------------------- тестови

    @Test
    @DisplayName("Каталог од базата: производите на главна категорија ги вклучуваат подкатегориите")
    void catalogFromDatabase() {
        Client client = new Client();

        JsonNode categories = client.get("/api/categories").json();
        assertThat(categories.size()).isGreaterThanOrEqualTo(4);

        JsonNode electronics = null;
        for (JsonNode c : categories) {
            if (c.get("name").asText().equals("Електроника")) {
                electronics = c;
            }
        }
        assertThat(electronics).as("категорија Електроника").isNotNull();
        assertThat(electronics.get("children").findValuesAsText("name")).contains("Лаптопи", "Телефони");

        // лаптопите се во подкатегоријата „Лаптопи“, а мора да се појават и во „Електроника“
        JsonNode products = client.get("/api/categories/" + electronics.get("id").asLong() + "/products").json();
        assertThat(products.findValuesAsText("name")).anyMatch(name -> name.contains("Dino Pro"));
    }

    @Test
    @DisplayName("Цела купувачка: додавање → купон → нарачка → залихата во базата е намалена")
    void fullPurchaseUpdatesDatabase() {
        Client client = new Client();
        long charger = client.productId("USB-C");
        int stockBefore = client.stock(charger);

        assertThat(client.addToCart(charger, 2).status()).isEqualTo(200);
        assertThat(client.applyCoupon("DINO10").status()).isEqualTo(200);

        // 2 × 1.490 = 2.980; купон −298; ДДВ 482,76; достава 150
        JsonNode cart = client.get("/api/cart").json();
        assertThat(cart.get("subtotal").decimalValue()).isEqualByComparingTo("2980.00");
        assertThat(cart.get("couponDiscount").decimalValue()).isEqualByComparingTo("298.00");
        assertThat(cart.get("total").decimalValue()).isEqualByComparingTo("3314.76");

        Response checkout = client.post("/api/checkout", null);
        assertThat(checkout.status()).isEqualTo(201);
        long orderId = checkout.json().get("id").asLong();
        assertThat(checkout.headers().getLocation()).hasToString("/api/orders/" + orderId);

        // нарачката е зачувана во базата и може повторно да се прочита
        JsonNode order = client.get("/api/orders/" + orderId).json();
        assertThat(order.get("total").decimalValue()).isEqualByComparingTo("3314.76");
        assertThat(order.get("coupon").asText()).isEqualTo("DINO10");

        // залихата во базата е намалена, кошничката е испразнета
        assertThat(client.stock(charger)).isEqualTo(stockBefore - 2);
        assertThat(client.get("/api/cart").json().get("items").size()).isZero();
    }

    @Test
    @DisplayName("Производ без залиха (од базата) → 409 Conflict")
    void outOfStockFromDatabase() {
        Client client = new Client();
        long gamer = client.productId("Gamer X");

        Response response = client.addToCart(gamer, 1);
        assertThat(response.status()).isEqualTo(409);
        assertThat(response.json().get("message").asText()).contains("Нема доволно залиха");
    }

    @Test
    @DisplayName("Валидација низ целиот стек: количина 0 → 400, кошничката останува празна")
    void validationThroughFullStack() {
        Client client = new Client();
        long charger = client.productId("USB-C");

        assertThat(client.addToCart(charger, 0).status()).isEqualTo(400);
        assertThat(client.get("/api/cart").json().get("items").size()).isZero();
    }

    @Test
    @DisplayName("Купони од базата: неактивен → 400, под минимум → не се применува, валиден → попуст")
    void couponsFromDatabase() {
        Client client = new Client();
        long charger = client.productId("USB-C");
        client.addToCart(charger, 1);                                    // 1.490 ден.

        assertThat(client.applyCoupon("SUMMER25").status()).isEqualTo(400);

        JsonNode belowMinimum = client.applyCoupon("BIG20").json();      // минимум 50.000
        assertThat(belowMinimum.get("couponRejected").asBoolean()).isTrue();
        assertThat(belowMinimum.get("couponDiscount").decimalValue()).isEqualByComparingTo("0");

        JsonNode valid = client.applyCoupon("dino10").json();            // минимум 1.000, мали букви
        assertThat(valid.get("coupon").asText()).isEqualTo("DINO10");
        assertThat(valid.get("couponDiscount").decimalValue()).isEqualByComparingTo("149.00");
    }

    @Test
    @DisplayName("Секој корисник (сесија) има своја кошничка")
    void sessionsAreIsolated() {
        Client alice = new Client();
        Client bob = new Client();
        long charger = alice.productId("USB-C");

        alice.addToCart(charger, 3);

        assertThat(alice.get("/api/cart").json().get("totalQuantity").asInt()).isEqualTo(3);
        assertThat(bob.get("/api/cart").json().get("items").size()).isZero();
    }

    @Test
    @DisplayName("REST API и HTML страниците делат иста кошничка")
    void apiAndUiShareTheCart() {
        Client client = new Client();
        long charger = client.productId("USB-C");
        client.addToCart(charger, 1);

        Response cartPage = client.get("/cart");
        assertThat(cartPage.status()).isEqualTo(200);
        assertThat(cartPage.text()).contains("USB-C полнач").contains("data-testid=\"checkout-button\"");

        assertThat(client.get("/").text()).contains("Електроника");
    }

    @Test
    @DisplayName("Сè или ништо во базата: друг корисник ја купил залихата пред нас → 409, ништо не се менува")
    void concurrentBuyersAllOrNothing() {
        Client alice = new Client();
        Client bob = new Client();
        long charger = alice.productId("USB-C");
        long air = alice.productId("Dino Air");          // мала залиха (2)
        int airStock = alice.stock(air);
        assumeTrue(airStock > 0, "Dino Air веќе е распродаден");

        // Алиса ги става во кошничка: полнач + целата залиха од Dino Air
        alice.addToCart(charger, 1);
        alice.addToCart(air, airStock);
        int chargerBefore = alice.stock(charger);

        // Боб ја купува целата залиха од Dino Air пред неа
        bob.addToCart(air, airStock);
        assertThat(bob.post("/api/checkout", null).status()).isEqualTo(201);
        assertThat(bob.stock(air)).isZero();

        // Нарачката на Алиса паѓа, а залихата на полначот во базата НЕ е намалена
        Response aliceCheckout = alice.post("/api/checkout", null);
        assertThat(aliceCheckout.status()).isEqualTo(409);
        assertThat(alice.stock(charger)).isEqualTo(chargerBefore);
        assertThat(alice.get("/api/cart").json().get("items").size()).isEqualTo(2);
    }
}
