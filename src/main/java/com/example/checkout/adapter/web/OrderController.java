package com.example.checkout.adapter.web;

import com.example.checkout.adapter.web.ApiViews.OrderView;
import com.example.checkout.adapter.web.ApiViews.PlaceOrderRequest;
import com.example.checkout.application.CheckoutException;
import com.example.checkout.application.IdempotentOrders;
import com.example.checkout.application.OrderService;
import com.example.checkout.application.PlacedOrder;
import com.example.checkout.application.Placement;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Заказы: оформление и чтение. Новый заказ — 201, повтор с тем же ключом — 200 тем же заказом. Поля тела
 * проверяются по порядку: сначала {@code cartId}, потом {@code idempotencyKey}.
 */
@RestController
@RequestMapping("/api/orders")
class OrderController {

    private final IdempotentOrders placing;
    private final OrderService orders;

    OrderController(IdempotentOrders placing, OrderService orders) {
        this.placing = placing;
        this.orders = orders;
    }

    @PostMapping
    ResponseEntity<OrderView> place(@RequestBody PlaceOrderRequest request) {
        if (request.cartId() == null || request.cartId().isBlank()) {
            throw CheckoutException.invalid("cartId");
        }
        PlacedOrder placed = placing.place(request.cartId(), OrderRequests.idempotencyKey(request.idempotencyKey()));
        return ResponseEntity.status(status(placed.placement())).body(OrderView.of(placed.order()));
    }

    @GetMapping("/{orderId}")
    OrderView get(@PathVariable String orderId) {
        return OrderView.of(orders.get(orderId));
    }

    private static HttpStatus status(Placement placement) {
        return switch (placement) {
            case CREATED -> HttpStatus.CREATED;
            case REPEATED -> HttpStatus.OK;
        };
    }
}
