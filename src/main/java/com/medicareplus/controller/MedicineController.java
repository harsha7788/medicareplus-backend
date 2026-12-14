package com.medicareplus.controller;

import com.medicareplus.dto.MedicineRequest;
import com.medicareplus.dto.MedicineUpdate;
import com.medicareplus.exception.ApiException;
import com.medicareplus.model.Medicine;
import com.medicareplus.repository.MedicineRepository;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/medicines")
public class MedicineController {

    private static final Set<String> CATEGORIES =
            Set.of("pain", "cold", "digestive", "diabetes", "heart", "antibiotic", "vitamins", "skin");

    private final MedicineRepository medicines;

    public MedicineController(MedicineRepository medicines) {
        this.medicines = medicines;
    }

    // GET /api/medicines  (everyone)
    @GetMapping
    public Map<String, Object> list() {
        return Map.of("medicines", medicines.findAllByOrderByNameAsc());
    }

    // GET /api/medicines/m1  (everyone)
    @GetMapping("/{id}")
    public Map<String, Object> one(@PathVariable String id) {
        return Map.of("medicine", find(id));
    }

    // POST /api/medicines  (admin only)
    @PostMapping
    public ResponseEntity<Map<String, Object>> add(@Valid @RequestBody MedicineRequest req) {
        if (!CATEGORIES.contains(req.category())) throw new ApiException(400, "Unknown category.");
        int mrp = req.mrp() == null ? req.price() : req.mrp();
        if (mrp < req.price()) throw new ApiException(400, "MRP cannot be lower than the selling price.");

        Medicine m = new Medicine();
        m.setId("m" + Long.toString(System.currentTimeMillis(), 36));
        m.setName(req.name().trim());
        m.setGeneric(req.generic().trim());
        m.setCategory(req.category());
        m.setManufacturer(req.manufacturer().trim());
        m.setPack(req.pack().trim());
        m.setPrice(req.price());
        m.setMrp(mrp);
        m.setStock(req.stock());
        m.setRx(req.rx());
        m.setDescription(req.description().trim());
        m.setUses(splitList(req.uses()));
        m.setDosage(req.dosage() == null ? "" : req.dosage().trim());
        m.setSideEffects(splitList(req.sideEffects()));
        return ResponseEntity.status(201).body(Map.of("medicine", medicines.save(m)));
    }

    // PATCH /api/medicines/m1  (admin only) - change stock and/or price
    @PatchMapping("/{id}")
    public Map<String, Object> update(@PathVariable String id, @RequestBody MedicineUpdate req) {
        Medicine m = find(id);
        if (req.stock() == null && req.price() == null) throw new ApiException(400, "Nothing to update.");
        if (req.stock() != null) {
            if (req.stock() < 0) throw new ApiException(400, "Stock must be 0 or more.");
            m.setStock(req.stock());
        }
        if (req.price() != null) {
            if (req.price() <= 0) throw new ApiException(400, "Price must be more than 0.");
            m.setPrice(req.price());
        }
        return Map.of("medicine", medicines.save(m));
    }

    private Medicine find(String id) {
        return medicines.findById(id).orElseThrow(() -> new ApiException(404, "Medicine not found."));
    }

    // "Cough, Cold" -> ["Cough", "Cold"]
    private List<String> splitList(String text) {
        if (text == null) return List.of();
        return Arrays.stream(text.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}