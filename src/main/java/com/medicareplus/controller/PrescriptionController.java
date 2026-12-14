package com.medicareplus.controller;

import com.medicareplus.exception.ApiException;
import com.medicareplus.model.Prescription;
import com.medicareplus.repository.PrescriptionRepository;
import com.medicareplus.repository.UserRepository;
import com.medicareplus.security.AuthUser;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/prescriptions")
public class PrescriptionController {

    // Only photos and PDFs are allowed
    private static final Set<String> ALLOWED = Set.of("image/jpeg", "image/png", "image/webp", "application/pdf");

    private final PrescriptionRepository prescriptions;
    private final UserRepository users;

    public PrescriptionController(PrescriptionRepository prescriptions, UserRepository users) {
        this.prescriptions = prescriptions;
        this.users = users;
    }

    // POST /api/prescriptions  (upload a file)
    @PostMapping
    public ResponseEntity<Map<String, Object>> upload(@AuthenticationPrincipal AuthUser me,
                                                      @RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) throw new ApiException(400, "Please choose a file.");
        if (!ALLOWED.contains(file.getContentType())) {
            throw new ApiException(400, "Upload a JPG, PNG, WEBP or PDF file.");
        }
        String filename = file.getOriginalFilename() == null ? "prescription" : file.getOriginalFilename();
        filename = filename.replaceAll("[^\\w.\\- ]", "_");
        if (filename.length() > 100) filename = filename.substring(0, 100);

        Prescription p = new Prescription();
        p.setUser(users.getReferenceById(me.id()));
        p.setFilename(filename);
        p.setMime(file.getContentType());
        p.setData(file.getBytes());
        prescriptions.save(p);
        return ResponseEntity.status(201)
                .body(Map.of("prescription", Map.of("id", p.getId(), "filename", p.getFilename())));
    }

    // GET /api/prescriptions/5  (view a file: only the owner or an admin)
    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> view(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        Prescription p = prescriptions.findById(id).orElse(null);
        if (p == null || (!me.isAdmin() && !p.getUser().getId().equals(me.id()))) {
            throw new ApiException(404, "Prescription not found.");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(p.getMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + p.getFilename() + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(p.getData());
    }
}