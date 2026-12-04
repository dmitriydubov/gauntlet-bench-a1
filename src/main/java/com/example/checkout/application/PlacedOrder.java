package com.example.checkout.application;

import com.example.checkout.domain.Order;

/**
 * Заказ, который получил запрос на оформление, и чем запрос закончился: новым заказом или повтором.
 */
public record PlacedOrder(Order order, Placement placement) {
}
