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
| `domain` | `Money`, `Product`, `Cart`, `CartLine`, `CartSnapshot`, `Order`, промокоды: `PromoCode`, `PromoType`, `PromoReason`, `PromoCheck`, `PromoCodePinning`; цена корзины: `CartPricing`, `PromoDiscount`, `PricedCart` | ни от кого |
| `application` | сервисы (`CatalogService`, `CartService`, `CartPrices`, `CartPromoCodeService`, `OrderService`, `PromoCodeService`, `PromoCheckService`), порты хранилищ, `CheckoutException` | `domain` |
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
| `POST /api/carts/{cartId}/promo-code` | `{"code"}` | 200, корзина с закреплённым промокодом; 400 `VALIDATION` `code` или `body`; 404 `NOT_FOUND`; 422 `PROMO_NOT_APPLICABLE`, `detail` — причина |
| `DELETE /api/carts/{cartId}/promo-code` | — | 200, корзина без промокода; 404 `NOT_FOUND` |

Корзина: `{"id", "items": [{"sku", "name", "price", "quantity", "total", "promotional"}], "subtotal",
"eligibleSubtotal", "promo": {"code", "applicable", "reason"}, "discount", "total"}`; `promo` — `null`, если промокод
не закреплён. Ключи идут в этом порядке во всех ответах с корзиной.
Заказ: `{"id", "cartId", "items", "subtotal", "total", "createdAt"}`.
Промокод: `{"code", "type", "value", "validFrom", "validTo", "usageLimit", "usedCount", "minOrderAmount", "active"}`.
`usedCount` — сколько заказов использовали промокод. Присланное в запросе значение сервис не учитывает: новый промокод
всегда создаётся с `usedCount` 0.

Акционный товар (`promotional: true`) уже продаётся по специальной цене.

## Промокоды

Код промокода — 4–20 латинских букв и цифр. Пробелы по краям сервис отбрасывает при любом вводе кода, регистр не
важен: код хранится и возвращается в верхнем регистре. Повтор кода без учёта регистра — 409 `DUPLICATE_CODE`,
`detail` — код.

Поля запроса на создание сервис проверяет в порядке таблицы; `detail` отказа 400 `VALIDATION` называет первое неверное
поле. Значение другого типа JSON (число вместо строки, `1.5` или `"100"` в `usageLimit`) — тоже неверное поле. Суммы
(`value` у `FIXED`, `minOrderAmount`) пишутся цифрами, не больше двух знаков после точки, без знака, пробелов и
экспоненты, не длиннее 1000 символов: `"500"`, `"99.9"`, `"0.01"`.

| Поле | Тип JSON | Правило |
|---|---|---|
| `code` | строка | 4–20 латинских букв и цифр после отбрасывания пробелов по краям |
| `type` | строка | `PERCENT` — процент от суммы без акционных товаров; `FIXED` — фиксированная сумма |
| `value` | строка | `PERCENT`: целое от 1 до 100, в ответе `"10"`; `FIXED`: сумма больше нуля, не больше двух знаков после точки, в ответе `"500.00"` |
| `validFrom`, `validTo` | строка | даты `ГГГГ-ММ-ДД`; `validTo` не раньше `validFrom` |
| `usageLimit` | целое число | от 1: сколько заказов могут использовать промокод |
| `minOrderAmount` | строка | необязательно, по умолчанию `"0.00"`: сумма от 0, сравнивается с суммой без акционных товаров |
| `active` | `true` / `false` | необязательно, по умолчанию `true` |

`null` в необязательном поле значит то же, что отсутствие поля.

Проверка применимости отвечает `{"code", "applicable", "reason"}`: `code` — запрошенный код в верхнем регистре без
пробелов по краям, `reason` — `null`, если промокод применим, иначе первая сработавшая причина в порядке таблицы.
Сумма без акционных товаров — сумма строк корзины с `promotional: false`.

| `reason` | Когда |
|---|---|
| `UNKNOWN_CODE` | промокода с таким кодом нет, в том числе код неверного формата |
| `INACTIVE` | `active: false` |
| `NOT_STARTED` | сегодня по Москве раньше `validFrom` |
| `EXPIRED` | сегодня по Москве позже `validTo` |
| `USAGE_LIMIT_REACHED` | `usedCount` не меньше `usageLimit` |
| `NO_ELIGIBLE_ITEMS` | сумма без акционных товаров равна нулю, в том числе в пустой корзине |
| `MIN_ORDER_NOT_MET` | сумма без акционных товаров меньше `minOrderAmount` |

Пустой или отсутствующий параметр `code` — 400 `VALIDATION`, `detail` — `code`; эта проверка идёт раньше поиска корзины.

## Промокод в корзине

`POST /api/carts/{cartId}/promo-code` закрепляет за корзиной применимый промокод вместо прежнего. Код проверяется
так же, как в проверке применимости. Отказы по порядку:

- нет `code`, он пустой, не строка JSON, запрос без тела или тело `null` — 400 `VALIDATION`, `detail` — `code`;
- тело с `Content-Type: application/json` не читается как JSON-объект — 400 `VALIDATION`, `detail` — `body`;
- нет корзины — 404;
- промокод не применим — 422 `PROMO_NOT_APPLICABLE`, `detail` — причина, и корзина не меняется.

Применение не засчитывает использование промокода. `DELETE` снимает промокод, в том числе если его не было.

Каждый ответ с корзиной считает скидку заново по текущему составу корзины и дате запроса по Москве:

- `PERCENT` — сумма без акционных товаров × `value` / 100;
- `FIXED` — `value`, но не больше суммы без акционных товаров;
- скидка не больше 30 % `subtotal` — суммы всей корзины вместе с акционными товарами — и не меньше нуля;
- процент и потолок округляются HALF_EVEN до копеек, `total` = `subtotal` − `discount`.

Закреплённый промокод, который перестал быть применим (например, вышел срок), остаётся закреплённым с
`applicable: false` и причиной, скидка — `"0.00"`. Добавление товара, закрепление, снятие и чтение одной корзины идут
под её замком: суммы и промокод одного ответа относятся к одному составу корзины.
