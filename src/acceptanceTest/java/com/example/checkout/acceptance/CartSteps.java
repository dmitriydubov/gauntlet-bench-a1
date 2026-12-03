package com.example.checkout.acceptance;

import io.cucumber.java.ru.Дано;
import io.cucumber.java.ru.Когда;
import java.time.LocalDateTime;

/**
 * Шаги корзин сценария: корзины по именам, добавление товара в именованную корзину и чтение корзины, в том числе
 * в заданный момент по Москве.
 */
public class CartSteps {

    private final Stand stand;
    private final StandClock clock;

    public CartSteps(Stand stand, StandClock clock) {
        this.stand = stand;
        this.clock = clock;
    }

    @Дано("пустая корзина {string}")
    public void namedEmptyCart(String name) {
        stand.nameCart(name, stand.createCart());
    }

    @Когда("в корзину {string} добавляют товар {word} в количестве {int}")
    public void addItemTo(String name, String sku, int quantity) {
        stand.addItem(stand.cartIdOf(name), sku, quantity);
    }

    @Когда("запрашивают корзину")
    public void readCart() {
        read(stand.cartId());
    }

    @Когда("запрашивают корзину {string}")
    public void readNamedCart(String name) {
        read(stand.cartIdOf(name));
    }

    @Когда("в {} по Москве запрашивают корзину")
    public void readCartAt(String time) {
        clock.setInMoscow(LocalDateTime.parse(time));
        readCart();
    }

    @Когда("за минуту до {} по Москве запрашивают корзину")
    public void readCartAMinuteBefore(String time) {
        clock.setInMoscow(LocalDateTime.parse(time).minusMinutes(1));
        readCart();
    }

    private void read(String cartId) {
        stand.get("/api/carts/" + Stand.encoded(cartId));
    }
}
