package com.medicareplus.controller;

import com.medicareplus.dto.OrderDto;
import com.medicareplus.dto.OrderRequest;
import com.medicareplus.exception.ApiException;
import com.medicareplus.security.AuthUser;
import com.medicareplus.service.OrderService;
import com.medicareplus.service.PaymentService;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final PaymentService payments;

    public OrderController(OrderService orderService, PaymentService payments) {
        this.orderService = orderService;
        this.payments = payments;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> place(@AuthenticationPrincipal AuthUser me,
                                                     @RequestBody OrderRequest req) {
        String id = orderService.placeOrder(me, req);
        OrderDto order = orderService.getOrder(id);
        Map<String, Object> payment = null;

        if ("online".equals(order.paymentMethod())) {
            try {
                payment = payments.createGatewayOrder(id, order.totals().total());
                orderService.setGatewayOrderId(id, (String) payment.get("gatewayOrderId"));
            } catch (RuntimeException e) {
                orderService.cancel(id, null); // give the stock back
                throw new ApiException(502,
                        "Could not reach the payment gateway. Your order was not placed - please try again.");
            }
        }

        Map<String, Object> body = new HashMap<>();
        body.put("order", orderService.getOrder(id));
        body.put("payment", payment);
        return ResponseEntity.status(201).body(body);
    }

    @GetMapping("/mine")
    public Map<String, Object> mine(@AuthenticationPrincipal AuthUser me) {
        return Map.of("orders", orderService.myOrders(me.id()));
    }

    @GetMapping // admin only
    public Map<String, Object> all() {
        return Map.of("orders", orderService.allOrders());
    }

    @PostMapping("/{id}/cancel")
    public Map<String, Object> cancel(@AuthenticationPrincipal AuthUser me, @PathVariable String id) {
        orderService.cancel(id, me);
        return Map.of("order", orderService.getOrder(id));
    }

    @PostMapping("/{id}/advance") // admin only
    public Map<String, Object> advance(@PathVariable String id) {
        orderService.advance(id);
        return Map.of("order", orderService.getOrder(id));
    }
}