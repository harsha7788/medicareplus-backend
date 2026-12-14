package com.medicareplus.service;

import com.medicareplus.model.CustomerOrder;
import com.medicareplus.repository.OrderRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OrderExpiryJob {

    private final OrderRepository orders;
    private final OrderService orderService;

    public OrderExpiryJob(OrderRepository orders, OrderService orderService) {
        this.orders = orders;
        this.orderService = orderService;
    }

    // Runs every 5 minutes
    @Scheduled(fixedRate = 5 * 60 * 1000)
    public void cancelUnpaidOrders() {
        Instant cutoff = Instant.now().minus(30, ChronoUnit.MINUTES);
        for (CustomerOrder o : orders.findByPaymentMethodAndPaymentStatusAndCancelledFalseAndCreatedAtBefore(
                "online", "Pending", cutoff)) {
            try {
                orderService.cancel(o.getId(), null);
            } catch (RuntimeException e) {
                // already changed - skip it
            }
        }
    }
}
