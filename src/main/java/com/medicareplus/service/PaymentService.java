package com.medicareplus.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class PaymentService {

    private final String keyId;
    private final String keySecret;
    private final RestClient razorpay = RestClient.create("https://api.razorpay.com/v1");

    public PaymentService(@Value("${app.razorpay.key-id}") String keyId,
                          @Value("${app.razorpay.key-secret}") String keySecret) {
        this.keyId = keyId;
        this.keySecret = keySecret;
    }

    // "razorpay" if keys are set, otherwise "mock" (demo)
    public String mode() {
        return keyId.isBlank() || keySecret.isBlank() ? "mock" : "razorpay";
    }

    // Creates a payment order that the website uses to open the payment popup
    public Map<String, Object> createGatewayOrder(String orderId, int amountRupees) {
        Map<String, Object> result = new HashMap<>();
        if (mode().equals("mock")) {
            result.put("mode", "mock");
            result.put("gatewayOrderId", "mock_" + orderId);
            result.put("amount", amountRupees * 100);
            return result;
        }
        Map<?, ?> rp = razorpay.post()
                .uri("/orders")
                .headers(h -> h.setBasicAuth(keyId, keySecret))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("amount", amountRupees * 100, "currency", "INR", "receipt", orderId))
                .retrieve()
                .body(Map.class);
        result.put("mode", "razorpay");
        result.put("gatewayOrderId", rp.get("id"));
        result.put("amount", rp.get("amount"));
        result.put("keyId", keyId);
        return result;
    }

    // Checks that a payment really came from Razorpay (HMAC-SHA256 signature)
    public boolean verifySignature(String gatewayOrderId, String paymentId, String signature) {
        if (gatewayOrderId == null || paymentId == null || signature == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal((gatewayOrderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8));
            String expected = HexFormat.of().formatHex(hash);
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            return false;
        }
    }
}