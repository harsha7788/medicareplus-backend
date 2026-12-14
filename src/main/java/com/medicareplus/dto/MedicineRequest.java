package com.medicareplus.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

// What the admin's "Add medicine" form sends
public record MedicineRequest(
        @NotBlank String name,
        @NotBlank String generic,
        @NotBlank String category,
        @NotBlank String manufacturer,
        @NotBlank String pack,
        @Min(1) int price,
        Integer mrp,
        @Min(0) int stock,
        boolean rx,
        @NotBlank String description,
        String uses,
        String dosage,
        String sideEffects) {
}