package com.medicareplus.dto;

// Admin changes stock or price (either can be left out)
public record MedicineUpdate(Integer stock, Integer price) {
}