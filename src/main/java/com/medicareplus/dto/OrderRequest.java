package com.medicareplus.dto;

import com.medicareplus.model.Address;
import java.util.List;

// What the checkout page sends
public record OrderRequest(List<Item> items, Address address, String paymentMethod, Long prescriptionId) {

    public record Item(String id, Integer qty) {}
}