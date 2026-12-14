package com.medicareplus.controller;

import com.medicareplus.exception.ApiException;
import com.medicareplus.model.ConsultMessage;
import com.medicareplus.model.Doctor;
import com.medicareplus.repository.ConsultMessageRepository;
import com.medicareplus.repository.DoctorRepository;
import com.medicareplus.repository.UserRepository;
import com.medicareplus.security.AuthUser;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    record MessageDto(Long id, String from, String text, Instant time) {}
    record SendRequest(String text) {}

    // Automatic doctor replies (real doctor accounts can come later)
    private static final List<String> REPLIES = List.of(
            "Thank you for sharing that. How long have you had these symptoms?",
            "I see. Do you have any other symptoms like fever, pain or tiredness?",
            "Are you currently taking any medicines, or do you have any allergies?",
            "Based on what you have told me, I would suggest rest, plenty of fluids, and monitoring your symptoms. "
                    + "If they get worse, please visit a clinic in person.",
            "I have noted this in your consultation summary. Is there anything else you would like to ask?");

    private final DoctorRepository doctors;
    private final ConsultMessageRepository messages;
    private final UserRepository users;

    public DoctorController(DoctorRepository doctors, ConsultMessageRepository messages, UserRepository users) {
        this.doctors = doctors;
        this.messages = messages;
        this.users = users;
    }

    // GET /api/doctors  (open to everyone)
    @GetMapping
    public Map<String, Object> list() {
        return Map.of("doctors", doctors.findAllByOrderByIdAsc());
    }

    // GET /api/doctors/d1/messages  (chat history)
    @GetMapping("/{id}/messages")
    public Map<String, Object> history(@AuthenticationPrincipal AuthUser me, @PathVariable String id) {
        findDoctor(id);
        return Map.of("messages", historyOf(me.id(), id));
    }

    // POST /api/doctors/d1/start  (start a chat)
    @PostMapping("/{id}/start")
    public Map<String, Object> start(@AuthenticationPrincipal AuthUser me, @PathVariable String id) {
        Doctor doc = findDoctor(id);
        if (!doc.isOnline()) throw new ApiException(400, "This doctor is offline right now.");
        if (historyOf(me.id(), id).isEmpty()) {
            String firstName = me.name().split(" ")[0];
            save(me.id(), doc, "doctor", "Hello " + firstName + ", I am " + doc.getName()
                    + ". Please describe your health concern.");
        }
        return Map.of("messages", historyOf(me.id(), id));
    }

    // POST /api/doctors/d1/messages  (send a message)
    @PostMapping("/{id}/messages")
    public ResponseEntity<Map<String, Object>> send(@AuthenticationPrincipal AuthUser me, @PathVariable String id,
                                                    @RequestBody SendRequest req) {
        Doctor doc = findDoctor(id);
        String text = req.text() == null ? "" : req.text().trim();
        if (text.isEmpty()) throw new ApiException(400, "Message is empty.");
        if (text.length() > 2000) text = text.substring(0, 2000);

        List<MessageDto> before = historyOf(me.id(), id);
        if (before.isEmpty()) throw new ApiException(400, "Start the consultation first.");

        save(me.id(), doc, "user", text);
        long asked = before.stream().filter(m -> m.from().equals("user")).count();
        save(me.id(), doc, "doctor", REPLIES.get((int) Math.min(asked, REPLIES.size() - 1)));
        return ResponseEntity.status(201).body(Map.of("messages", historyOf(me.id(), id)));
    }

    private Doctor findDoctor(String id) {
        return doctors.findById(id).orElseThrow(() -> new ApiException(404, "Doctor not found."));
    }

    private List<MessageDto> historyOf(Long userId, String doctorId) {
        return messages.findByUserIdAndDoctorIdOrderByIdAsc(userId, doctorId).stream()
                .map(m -> new MessageDto(m.getId(), m.getSender(), m.getBody(), m.getCreatedAt()))
                .toList();
    }

    private void save(Long userId, Doctor doc, String sender, String body) {
        ConsultMessage m = new ConsultMessage();
        m.setUser(users.getReferenceById(userId));
        m.setDoctor(doc);
        m.setSender(sender);
        m.setBody(body);
        messages.save(m);
    }
}
