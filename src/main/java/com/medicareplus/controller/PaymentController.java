package com.medicareplus.controller;

import com.medicareplus.dto.OrderDto;
import com.medicareplus.exception.ApiException;
import com.medicareplus.security.AuthUser;
import com.medicareplus.service.OrderService;
import com.medicareplus.service.PaymentService;
import java.util.HashMap;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    record OrderIdRequest(String orderId) {}
    record VerifyRequest(String orderId, String razorpay_order_id, String razorpay_payment_id,
                         String razorpay_signature) {}

    private final PaymentService payments;
    private final OrderService orderService;

    public PaymentController(PaymentService payments, OrderService orderService) {
        this.payments = payments;
        this.orderService = orderService;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        return Map.of("mode", payments.mode());
    }

    // Real Razorpay: the website sends the payment details here to be checked
    @PostMapping("/verify")
    public Map<String, Object> verify(@AuthenticationPrincipal AuthUser me, @RequestBody VerifyRequest req) {
        if (!payments.mode().equals("razorpay")) throw new ApiException(400, "Razorpay is not configured.");
        if (!payments.verifySignature(req.razorpay_order_id(), req.razorpay_payment_id(), req.razorpay_signature())) {
            throw new ApiException(400,
                    "Payment could not be verified. If money was deducted, it will be refunded automatically.");
        }
        orderService.markPaid(me, req.orderId(), req.razorpay_order_id(), req.razorpay_payment_id());
        return Map.of("order", orderService.getOwnOrder(me, req.orderId()));
    }

    // Demo payment: only works when there are NO Razorpay keys
    @PostMapping("/mock-confirm")
    public Map<String, Object> mockConfirm(@AuthenticationPrincipal AuthUser me, @RequestBody OrderIdRequest req) {
        if (!payments.mode().equals("mock")) {
            throw new ApiException(400, "Demo payments are disabled because Razorpay is configured.");
        }
        orderService.markPaid(me, req.orderId(), null, "mockpay_" + System.currentTimeMillis());
        return Map.of("order", orderService.getOwnOrder(me, req.orderId()));
    }

    // Try paying again for an unpaid order
    @PostMapping("/retry")
    public Map<String, Object> retry(@AuthenticationPrincipal AuthUser me, @RequestBody OrderIdRequest req) {
        OrderDto order = orderService.getOwnOrder(me, req.orderId());
        Map<String, Object> body = new HashMap<>();
        if ("Paid".equals(order.paymentStatus())) {
            body.put("order", order);
            body.put("payment", null);
            return body;
        }
        if (order.cancelled() || !"Pending".equals(order.paymentStatus())) {
            throw new ApiException(400, "This order does not need online payment.");
        }
        Map<String, Object> payment = payments.createGatewayOrder(order.id(), order.totals().total());
        orderService.setGatewayOrderId(order.id(), (String) payment.get("gatewayOrderId"));
        body.put("order", orderService.getOrder(order.id()));
        body.put("payment", payment);
        return body;
    }
}
