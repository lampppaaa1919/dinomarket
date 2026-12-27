# 🦖 DinoMarket

Симулација на онлајн пазар со производи и услуги во повеќе категории и подкатегории.
Апликацијата е изработена како предмет на тестирање за проектот по **Софтверски квалитет и тестирање** (ФИНКИ).

## Технологии

- Java 17, Spring Boot 3.5
- Spring MVC + Thymeleaf (UI)
- Spring Data JPA + H2 (in-memory база)

## Стартување

1. Отвори ја папката `dinomarket` во IntelliJ (File → Open → избери ја папката со `pom.xml`).
2. Почекај IntelliJ да ги симне Maven зависностите.
3. Стартувај ја класата `DinoMarketApplication`.
4. Отвори http://localhost:8080

H2 конзола: http://localhost:8080/h2-console (JDBC URL: `jdbc:h2:mem:dinomarket`, user: `sa`, без лозинка).

## Функционалности

- Категории и подкатегории (на пр. Електроника → Лаптопи)
- Производи (со залиха) и услуги (без ограничена залиха)
- Пребарување по име
- Кошничка: додавање, зголемување/намалување, промена на количина, отстранување
- Проверка на залиха при секоја промена во кошничката и при нарачка
- Купони за попуст
- Нарачка со намалување на залихата

## REST API

Покрај HTML страниците, апликацијата има JSON API под `/api`.
Кошничката се чува во сесијата (cookie `JSESSIONID`) — иста е за UI-то и за API-то.

| Метод | Патека | Тело | Опис |
|-------|--------|------|------|
| GET | `/api/categories` | | Дрво на категории |
| GET | `/api/categories/{id}` | | Категорија со подкатегории |
| GET | `/api/categories/{id}/products` | | Производи во категоријата и подкатегориите |
| GET | `/api/products?search=текст` | | Пребарување |
| GET | `/api/products/{id}` | | Еден производ |
| GET | `/api/cart` | | Кошничка со пресметка |
| POST | `/api/cart/items` | `{"productId": 6, "quantity": 2}` | Додавање |
| PATCH | `/api/cart/items/{productId}` | `{"quantity": 5}` | Нова количина (0 = отстрани) |
| DELETE | `/api/cart/items/{productId}` | | Отстранување |
| DELETE | `/api/cart` | | Празнење |
| POST | `/api/cart/coupon` | `{"code": "DINO10"}` | Купон |
| DELETE | `/api/cart/coupon` | | Отстранување купон |
| POST | `/api/checkout` | | Нарачка → **201 Created** + `Location` |
| GET | `/api/orders/{id}` | | Детали за нарачка |
| GET | `/api/supplier/products` | | Понуда од надворешното API на добавувачот |
| POST | `/api/supplier/import` | | Увоз на понудата во каталогот |

Статус кодови при грешка (тело: `{status, error, message, path, timestamp}`):

| Статус | Кога |
|--------|------|
| 400 Bad Request | невалидна количина, невалиден/неактивен купон, празна кошничка, невалиден JSON |
| 404 Not Found | непостоечки производ, категорија или нарачка |
| 409 Conflict | нема доволно залиха |
| 502 Bad Gateway | добавувачот не е достапен |

## Надворешно API (добавувач)

```
POST /api/supplier/import → SupplierService → SupplierClient → HTTP GET {supplier.api.url}/products
                                  ↓
                               H2 база → каталог, кошничка, нарачка
```

Стандардно `supplier.api.url` покажува на **мокирано API** во истата апликација (`/mock-supplier/products`),
што ги враќа производите од `src/main/resources/mock-supplier/products.json`. За други производи, смени го тој фајл.
За вистинско API, во `application.properties` смени ја адресата и стави `supplier.mock.enabled=false`.

При увоз: веќе увезен производ (ист `sku`) се прескокнува, а невалиден (без цена, непозната ДДВ стапка...) се одбива.

## Postman / Newman

Колекцијата `postman/DinoMarket.postman_collection.json` има **53 барања и 131 тест**
(каталог, кошничка, валидација, купони, пресметки, нарачка, добавувач).

**Во Postman:** Import → избери го фајлот → десен клик на колекцијата → **Run collection**.
Барањата мора да се извршуваат по редослед, бидејќи делат кошничка и променливи.

**Од командна линија (Newman)** — потребен е Node.js:

```bash
npx newman run postman/DinoMarket.postman_collection.json
```

Со HTML извештај:

```bash
npx -p newman -p newman-reporter-htmlextra newman run postman/DinoMarket.postman_collection.json -r cli,htmlextra --reporter-htmlextra-export target/newman-report.html
```

Апликацијата мора да работи на `http://localhost:8080` (променлива `baseUrl`).

## Правила за пресметка на цени (`PriceCalculator`)

Цените на производите се **без ДДВ**.

| # | Правило |
|---|---------|
| 1 | Цена по единица = цена × (100 − попуст на производот) / 100, заокружено на 2 децимали |
| 2 | Попуст за количина: 10+ парчиња од ист производ → дополнителни 5% на ставката |
| 3 | Купон: % попуст на целата нарачка, само ако е активен и меѓузбирот ≥ минималниот износ |
| 4 | ДДВ по ставка, на износот по купонот: 18% (стандардна), 10% (повластена), 5% (преференцијална) |
| 5 | Достава: 150 ден. ако има физички производ и меѓузбирот (пред купонот) < 3.000 ден.; инаку бесплатна |
| 6 | Нарачка само со услуги → нема достава |
| 7 | Вкупно = меѓузбир − попуст од купон + ДДВ + достава |

## Правила за кошничката (`CartService`)

- Количина по производ: од 1 до 99
- Не може да се додаде повеќе од залихата (освен за услуги)
- Додавање на ист производ ги собира количините
- Намалување до 0 или поставување количина 0 го отстранува производот
- Купоните не се чувствителни на големи/мали букви; неактивен купон не се прифаќа

## Почетни податоци

| Купон | Попуст | Минимум | Активен |
|-------|--------|---------|---------|
| DINO10 | 10% | 1.000 ден. | да |
| WELCOME5 | 5% | — | да |
| BIG20 | 20% | 50.000 ден. | да |
| SUMMER25 | 25% | — | **не** |

Производи за тестирање на рабни случаи:
- „Лаптоп Dino Gamer X“ и „Домати (1 kg)“: **нема залиха**
- „Лаптоп Dino Air 13“: залиха само **2**
- „Јаболка (1 kg)“: евтин производ, погоден за тестирање попуст за количина (10+)

## Тестови

| Алатка / техника | Тест класа | Што тестира |
|---|---|---|
| JUnit 5 (ISP, гранични вредности) | `service/PriceCalculatorTest` | секое правило за цени, граници (9/10 парчиња, 2.999,99/3.000 ден.), регресиски тестови |
| ⭐ **jqwik** (property-based) | `service/PriceCalculatorPropertiesTest` | 11 својства × 1000 случајни кошнички; го најде баг #1 |
| JUnit 5 + Mockito | `service/CartServiceTest` | кошничка: количина, залиха, купони (базата е mock) |
| JUnit 5 + Mockito | `service/CheckoutServiceTest` | нарачка: намалување залиха, „сè или ништо“, купон во нарачката |
| JUnit 5 + Mockito | `service/CatalogServiceTest` | подкатегории на сите нивоа, патека, пребарување |
| ⭐ **Spring MVC Test (MockMvc)** | `web/CartControllerTest` | HTML страници: view, model, redirect, flash пораки |
| ⭐ **Spring MVC Test (MockMvc)** | `web/api/CartApiControllerTest` | REST API: статус кодови, JSON, валидација, грешки |
| Интеграциски тестови (`@SpringBootTest` + вистински Tomcat) | `integration/ApiIntegrationTest` | API → сервис → база без mock-ови: цела купувачка, залиха во базата, сесии, „сè или ништо“ меѓу двајца купувачи |
| JUnit 5 + Mockito | `service/SupplierServiceTest` | увоз од добавувач: мапирање, дупликати, невалидни производи |
| ⭐ **WireMock** + `@SpringBootTest` | `integration/SupplierIntegrationTest` | надворешно API преку вистински HTTP: увоз → продажба, грешки 500/404, невалиден JSON, прекин, timeout |
| ⭐ **PIT** (mutation testing) | — (ги користи тестовите погоре) | mutation score за `service.*` и `model.*` |
| ⭐ **JaCoCo** | — | покриеност на кодот (линии, гранки) |
| Postman + ⭐ **Newman** | `postman/DinoMarket.postman_collection.json` | 53 барања, 131 проверка врз вистинската апликација |

### Стартување

| Што | Команда | Извештај |
|---|---|---|
| Сите тестови + покриеност | `mvn test` | `target/site/jacoco/index.html` |
| Mutation testing | `mvn test-compile org.pitest:pitest-maven:mutationCoverage` | `target/pit-reports/index.html` |
| REST API (апликацијата мора да работи) | `npx newman run postman/DinoMarket.postman_collection.json` | конзола |

Во IntelliJ: десен клик на `src/test/java` → **Run 'All Tests'** (или **Run with Coverage**).

## Пронајдени багови

### Баг #1: купонот можеше да ја зголеми цената (пронајден со jqwik, ✅ поправен)

Својството `couponNeverIncreasesTotal` („купонот никогаш не ја зголемува вкупната цена“) падна.
jqwik го најде и го смали (shrinking) овој контрапример:

| | Без купон | Со купон 1% (пред поправката) |
|---|---|---|
| Меѓузбир | 3.000,00 | 3.000,00 |
| Попуст | 0 | −30,00 |
| ДДВ 18% | 540,00 | 534,60 |
| Достава | **0** (≥ 3.000) | **150,00** (2.970 < 3.000) |
| **Вкупно** | **3.540,00** | **3.654,60** ❌ |

Купонот го спушташе износот под прагот за бесплатна достава, па купувачот плаќаше повеќе.
Ниеден од 23-те тестови со рачно избрани примери во `PriceCalculatorTest` не го фати ова.

**Поправка** во `PriceCalculator.calculate()`: прагот за достава се проверува на меѓузбирот **пред** купонот:

```java
// пред:
BigDecimal shipping = calculateShipping(afterCoupon, hasPhysicalProduct);
// после:
BigDecimal shipping = calculateShipping(subtotal, hasPhysicalProduct);
```

По поправката: 3.000 + купон 1% = **3.504,60 ден.** (помалку од 3.540). Смалениот контрапример е зачуван
како регресиски тест во `PriceCalculatorTest` → „Регресиски тестови“.

## Структура

```
src/main/java/com/dinomarket/
├── model/        ентитети (Category, Product, Coupon, CustomerOrder) и Cart
├── repository/   Spring Data JPA репозиториуми
├── service/      бизнис логика (PriceCalculator, CartService, CheckoutService, CatalogService, SupplierService)
├── supplier/     клиент за надворешното API и мокираното API
├── web/          UI контролери (CatalogController, CartController)
│   └── api/      REST API (CatalogApiController, CartApiController, SupplierApiController, ApiExceptionHandler, dto/)
├── exception/    бизнис исклучоци
└── config/       DataSeeder (почетни податоци)
postman/          Postman колекција за REST API-то
```

Елементите во UI имаат `data-testid` атрибути за полесно пишување на UI тестови.
