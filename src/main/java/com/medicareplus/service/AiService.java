package com.medicareplus.service;

import com.medicareplus.dto.OrderDto;
import com.medicareplus.model.Medicine;
import com.medicareplus.security.AuthUser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private final String apiKey;
    private final String model;
    private final RestClient anthropic = RestClient.create("https://api.anthropic.com");

    public AiService(@Value("${app.ai.api-key}") String apiKey, @Value("${app.ai.model}") String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    public boolean enabled() {
        return !apiKey.isBlank();
    }

    public Map<String, Object> reply(List<Map<String, String>> messages, List<Medicine> medicines,
                                     AuthUser user, List<OrderDto> orders) {
        String text = null;
        boolean usedAi = false;
        if (enabled()) {
            try {
                text = askClaude(messages, systemPrompt(medicines, user, orders));
                usedAi = text != null && !text.isBlank();
            } catch (RuntimeException e) {
                log.warn("AI unavailable, using fallback: {}", e.getMessage());
            }
        }
        if (!usedAi) {
            String last = messages.get(messages.size() - 1).get("content");
            text = ruleBasedReply(last, medicines, user, orders);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("reply", text);
        result.put("ai", usedAi);
        result.put("links", linksFor(text, medicines));
        return result;
    }

    private String askClaude(List<Map<String, String>> messages, String system) {
        Map<String, Object> body = Map.of(
                "model", model,
                "max_tokens", 400,
                "system", system,
                "messages", messages);
        Map<?, ?> res = anthropic.post()
                .uri("/v1/messages")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
        StringBuilder sb = new StringBuilder();
        for (Object block : (List<?>) res.get("content")) {
            Map<?, ?> b = (Map<?, ?>) block;
            if ("text".equals(b.get("type"))) sb.append(b.get("text"));
        }
        return sb.toString().trim();
    }

    // The safety rules the AI must follow
    private String systemPrompt(List<Medicine> medicines, AuthUser user, List<OrderDto> orders) {
        String catalogue = medicines.stream()
                .map(m -> "- " + m.getName() + " (" + m.getGeneric() + ") | Rs " + m.getPrice() + " | stock: "
                        + m.getStock() + " | " + (m.isRx() ? "prescription required" : "no prescription needed")
                        + " | uses: " + String.join(", ", m.getUses()))
                .collect(Collectors.joining("\n"));
        String orderInfo;
        if (user == null) {
            orderInfo = "The customer is not logged in. If they ask about orders, ask them to log in.";
        } else if (orders.isEmpty()) {
            orderInfo = "The customer has no orders yet.";
        } else {
            orderInfo = orders.stream()
                    .map(o -> "- " + o.id() + ": " + statusOf(o) + ", total Rs " + o.totals().total()
                            + ", payment " + o.paymentStatus())
                    .collect(Collectors.joining("\n"));
        }
        return """
                You are the customer assistant for MediCare+, an online pharmacy in India.
                You help with: medicines in our catalogue, price and stock, the customer's orders, payments
                (UPI, cards, cash on delivery), prescriptions, delivery (free above Rs 499, otherwise Rs 40)
                and booking a chat with our online doctors.

                Safety rules - always follow them:
                - You are not a doctor. Never diagnose, never tell someone which medicine or dose to take for
                  their condition, and never suggest prescription (Rx) medicines without a prescription.
                - You may share general information from our catalogue (common uses, common side effects).
                - For any symptom or personal health question, suggest our Consult Doctor page or their own doctor.
                - For an emergency (chest pain, trouble breathing, severe bleeding, overdose, thoughts of
                  self-harm), tell them to call 112 or go to the nearest hospital immediately.
                - Only use the data below. Never invent medicines, prices, stock or order details.
                - Keep answers short (2-4 sentences), friendly and plain.

                Medicine catalogue (live):
                %s

                Customer: %s
                Their recent orders:
                %s
                """.formatted(catalogue, user == null ? "guest" : user.name(), orderInfo);
    }

    // Simple answers when there's no API key
    private String ruleBasedReply(String text, List<Medicine> medicines, AuthUser user, List<OrderDto> orders) {
        String t = text.toLowerCase();
        if (t.matches("^(hi|hello|hey|namaste)\\b.*")) {
            return "Hello! I can tell you about a medicine, check stock, or track your order. "
                    + "Try \"what is paracetamol for?\" or \"where is my order?\"";
        }
        if (t.matches(".*(order|track|deliver|status).*")) {
            if (user == null) return "Please log in so I can look up your orders.";
            if (orders.isEmpty()) return "You have no orders yet. Once you place one, I can track it for you.";
            OrderDto o = orders.get(0);
            return "Your latest order " + o.id() + " (Rs " + o.totals().total() + ") is currently: "
                    + statusOf(o) + ". Payment: " + o.paymentStatus() + ".";
        }
        if (t.matches(".*(pay|upi|card|cod|cash).*")) {
            return "We accept UPI, debit/credit cards and Cash on Delivery. Online payments are processed by Razorpay.";
        }
        if (t.matches(".*(doctor|consult|appointment).*")) {
            return "You can chat with a certified doctor online from the Consult Doctor page. Consultations start at Rs 299.";
        }
        if (t.matches(".*(prescription|rx).*")) {
            return "Medicines marked Rx need a valid prescription. Upload it at checkout, or get one from our online doctors.";
        }
        List<String> words = Arrays.stream(t.replaceAll("[^a-z0-9 ]", " ").split("\\s+"))
                .filter(w -> w.length() > 3).toList();
        for (Medicine m : medicines) {
            for (String w : words) {
                if (m.getName().toLowerCase().contains(w) || m.getGeneric().toLowerCase().contains(w)) {
                    return m.getName() + ": " + m.getDescription() + " Common uses: " + String.join(", ", m.getUses())
                            + ". Price Rs " + m.getPrice() + ", "
                            + (m.getStock() > 0 ? m.getStock() + " in stock" : "out of stock") + "."
                            + (m.isRx() ? " Needs a prescription." : "");
                }
            }
        }
        return "Sorry, I didn't understand that. I can help with medicine info, stock, orders, payments and doctor "
                + "consultations. For health concerns, please consult a doctor.";
    }

    // Medicine names in the reply become clickable links on the website
    private List<Map<String, String>> linksFor(String reply, List<Medicine> medicines) {
        String lower = reply.toLowerCase();
        List<Map<String, String>> links = new ArrayList<>();
        for (Medicine m : medicines) {
            String firstWord = m.getName().toLowerCase().split(" ")[0];
            boolean mentioned = lower.contains(m.getName().toLowerCase())
                    || (firstWord.length() > 5 && !firstWord.equals("vitamin") && lower.contains(firstWord));
            if (mentioned && links.size() < 3) {
                links.add(Map.of("to", "/medicine/" + m.getId(), "label", m.getName()));
            }
        }
        return links;
    }

    private String statusOf(OrderDto o) {
        return o.cancelled() ? "Cancelled" : OrderService.STEPS.get(o.status());
    }
}