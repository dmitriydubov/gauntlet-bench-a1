# checkout

Учебный сервис оформления заказа: каталог товаров, корзина, заказы. Хранилище — в памяти процесса.

Стек: Java 21, Gradle 8.14 (`./gradlew`), Spring Boot 4.0.7, JUnit 6.

```bash
./gradlew test
./gradlew bootRun
```

## Устройство

Пакеты `com.example.checkout`:

| Пакет | Что | От кого зависит |
|---|---|---|
| `domain` | `Money`, `Product`, `Cart`, `CartLine`, `Order`, промокоды: `PromoCode`, `PromoType`, `PromoReason`, `PromoCheck` | ни от кого |
| `application` | сервисы (`CatalogService`, `CartService`, `OrderService`, `PromoCodeService`, `PromoCheckService`), порты хранилищ, `CheckoutException` | `domain` |
| `adapter.web` | HTTP API, JSON-представления, обработка ошибок | `application`, `domain` |
| `adapter.memory` | хранилища в памяти | `application`, `domain` |
| `config` | сборка приложения: бины сервисов, хранилищ, `Clock` | все остальные |

## Соглашения

- Деньги — `Money`: рубли с копейками, всегда два знака, округление HALF_EVEN. В JSON сумма — строка `"1234.50"`.
- Время — только из бина `Clock` (UTC). Тесты подставляют свой `Clock`.
- Даты действия промокода — календарные даты по Москве (`Europe/Moscow`), обе границы включительно; «сегодня» —
  дата по Москве по часам `Clock`.
- Отказ — `CheckoutException`. Клиент получает `{"error": "<КОД>", "detail": "<подробность>"}`:
  400 — `VALIDATION` (`detail` — имя поля), 404 — `NOT_FOUND`, 409 — конфликт, 422 — бизнес-правило.

## API

| Метод и путь | Тело запроса | Ответ |
|---|---|---|
| `POST /api/products` | `{"sku", "name", "price", "promotional"}` | 201, товар; 409 `DUPLICATE_SKU` |
| `GET /api/products/{sku}` | — | 200, товар |
| `POST /api/carts` | — | 201, корзина |
| `POST /api/carts/{cartId}/items` | `{"sku", "quantity"}` | 200, корзина |
| `GET /api/carts/{cartId}` | — | 200, корзина |
| `POST /api/orders` | `{"cartId"}` | 201, заказ; 422 `EMPTY_CART` |
| `GET /api/orders/{orderId}` | — | 200, заказ |
| `POST /api/promo-codes` | `{"code", "type", "value", "validFrom", "validTo", "usageLimit", "minOrderAmount", "active"}` | 201, промокод; 400 `VALIDATION` с первым неверным полем; 409 `DUPLICATE_CODE` |
| `GET /api/promo-codes/{code}` | — | 200, промокод; 404 `NOT_FOUND` |
| `GET /api/carts/{cartId}/promo-check?code=` | — | 200, `{"code", "applicable", "reason"}`; 400 `VALIDATION` `code`; 404 `NOT_FOUND` |

Корзина: `{"id", "items": [{"sku", "name", "price", "quantity", "total", "promotional"}], "subtotal"}`.
Заказ: `{"id", "cartId", "items", "subtotal", "total", "createdAt"}`.
Промокод: `{"code", "type", "value", "validFrom", "validTo", "usageLimit", "usedCount", "minOrderAmount", "active"}`.
Код промокода сервис хранит и возвращает в верхнем регистре; регистр и пробелы по краям при вводе не важны.
`value` — строка: у `PERCENT` целое число (`"10"`), у `FIXED` сумма (`"500.00"`). Поля запроса сервис проверяет по
порядку `code`, `type`, `value`, `validFrom`, `validTo`, `usageLimit`, `minOrderAmount`, `active`, и `detail` отказа
называет первое неверное. Значение другого типа JSON (число вместо строки, `1.5` или `"100"` в `usageLimit`) — тоже
неверное поле. Правила полей и причины `reason` — `docs/series.md`, задача 1.

Акционный товар (`promotional: true`) уже продаётся по специальной цене.
