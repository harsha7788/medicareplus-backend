package com.medicareplus.controller;

import com.medicareplus.dto.OrderDto;
import com.medicareplus.exception.ApiException;
import com.medicareplus.repository.MedicineRepository;
import com.medicareplus.security.AuthUser;
import com.medicareplus.service.AiService;
import com.medicareplus.service.OrderService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    record ChatMessage(String role, String content) {}
    record ChatRequest(List<ChatMessage> messages) {}

    private final AiService ai;
    private final MedicineRepository medicines;
    private final OrderService orderService;

    public ChatController(AiService ai, MedicineRepository medicines, OrderService orderService) {
        this.ai = ai;
        this.medicines = medicines;
        this.orderService = orderService;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("ai", ai.enabled());
    }

    // Works for guests too (then "me" is null)
    @PostMapping
    public Map<String, Object> chat(@AuthenticationPrincipal AuthUser me, @RequestBody ChatRequest req) {
        List<ChatMessage> raw = req.messages() == null ? List.of() : req.messages();
        List<Map<String, String>> messages = new ArrayList<>();
        for (ChatMessage m : raw.subList(Math.max(0, raw.size() - 10), raw.size())) {
            String role = "assistant".equals(m.role()) ? "assistant" : "user";
            String content = m.content() == null ? "" : m.content().trim();
            if (content.isEmpty()) continue;
            if (content.length() > 1000) content = content.substring(0, 1000);
            if (!messages.isEmpty() && messages.get(messages.size() - 1).get("role").equals(role)) {
                Map<String, String> prev = messages.get(messages.size() - 1);
                prev.put("content", prev.get("content") + "\n" + content);
            } else {
                Map<String, String> msg = new HashMap<>();
                msg.put("role", role);
                msg.put("content", content);
                messages.add(msg);
            }
        }
        while (!messages.isEmpty() && !messages.get(0).get("role").equals("user")) messages.remove(0);
        if (messages.isEmpty() || !messages.get(messages.size() - 1).get("role").equals("user")) {
            throw new ApiException(400, "Please type a message.");
        }

        List<OrderDto> orders = me == null ? List.of() : orderService.recentOrders(me.id());
        return ai.reply(messages, medicines.findAllByOrderByNameAsc(), me, orders);
    }
}