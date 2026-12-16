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

Статус кодови при грешка (тело: `{status, error, message, path, timestamp}`):

| Статус | Кога |
|--------|------|
| 400 Bad Request | невалидна количина, невалиден/неактивен купон, празна кошничка, невалиден JSON |
| 404 Not Found | непостоечки производ, категорија или нарачка |
| 409 Conflict | нема доволно залиха |

## Postman / Newman

Колекцијата `postman/DinoMarket.postman_collection.json` има **47 барања и 119 тестови**
(каталог, кошничка, валидација, купони, пресметки, нарачка).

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
| 5 | Достава: 150 ден. ако има физички производ и износот по купонот < 3.000 ден.; инаку бесплатна |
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

```
src/test/java/com/dinomarket/
├── DinoMarketApplicationTests.java          контекстот се стартува
├── service/
│   ├── PriceCalculatorTest.java             JUnit 5: примери за секое правило за цени
│   ├── PriceCalculatorPropertiesTest.java   ⭐ jqwik: својства, 1000 случајни примери секое
│   └── CartServiceTest.java                 JUnit 5 + Mockito: кошничка без база
└── web/
    ├── CartControllerTest.java              ⭐ MockMvc: HTML страници, redirect, flash пораки
    └── api/CartApiControllerTest.java       ⭐ MockMvc: REST API, статус кодови, JSON, валидација
```

Стартување: во IntelliJ десен клик на `src/test/java` → **Run 'All Tests'**, или `mvn test`.

## Пронајдени багови

### Баг #1: купонот може да ја зголеми цената (пронајден со jqwik)

Својството `couponNeverIncreasesTotal` во `PriceCalculatorPropertiesTest` **паѓа**.
jqwik наоѓа контрапример како овој:

| | Без купон | Со купон 1% |
|---|---|---|
| Меѓузбир | 3.000,00 | 3.000,00 |
| Попуст | 0 | −30,00 |
| ДДВ 18% | 540,00 | 534,60 |
| Достава | **0** (≥ 3.000) | **150,00** (2.970 < 3.000) |
| **Вкупно** | **3.540,00** | **3.654,60** ❌ |

Купонот го спушта износот под прагот за бесплатна достава, па купувачот плаќа повеќе.
Примерите во `PriceCalculatorTest` не го фатија ова.

**Поправка** во `PriceCalculator.calculate()`: прагот за достава се проверува на меѓузбирот **пред** купонот:

```java
// пред:
BigDecimal shipping = calculateShipping(afterCoupon, hasPhysicalProduct);
// после:
BigDecimal shipping = calculateShipping(subtotal, hasPhysicalProduct);
```

## Структура

```
src/main/java/com/dinomarket/
├── model/        ентитети (Category, Product, Coupon, CustomerOrder) и Cart
├── repository/   Spring Data JPA репозиториуми
├── service/      бизнис логика (PriceCalculator, CartService, CheckoutService, CatalogService)
├── web/          UI контролери (CatalogController, CartController)
│   └── api/      REST API (CatalogApiController, CartApiController, ApiExceptionHandler, dto/)
├── exception/    бизнис исклучоци
└── config/       DataSeeder (почетни податоци)
postman/          Postman колекција за REST API-то
```

Елементите во UI имаат `data-testid` атрибути за полесно пишување на UI тестови.
