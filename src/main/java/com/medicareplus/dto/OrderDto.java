package com.medicareplus.dto;

import com.medicareplus.model.Address;
import com.medicareplus.model.CustomerOrder;
import java.time.Instant;
import java.util.List;

// What the API sends back about an order
public record OrderDto(
        String id, List<ItemDto> items, Address address, Totals totals, boolean needsRx,
        Long prescriptionId, String prescriptionName, String paymentMethod, String paymentStatus,
        int status, boolean cancelled, Instant createdAt, String customer, String customerEmail) {

    public record ItemDto(String id, String name, int price, int mrp, int qty, boolean rx) {}

    public record Totals(int subtotal, int savings, int delivery, int total) {}

    public static OrderDto from(CustomerOrder o) {
        List<ItemDto> items = o.getItems().stream()
                .map(i -> new ItemDto(i.getMedicineId(), i.getName(), i.getPrice(), i.getMrp(), i.getQty(), i.isRx()))
                .toList();
        return new OrderDto(
                o.getId(), items, o.getAddress(),
                new Totals(o.getSubtotal(), o.getSavings(), o.getDelivery(), o.getTotal()),
                o.isNeedsRx(),
                o.getPrescription() == null ? null : o.getPrescription().getId(),
                o.getPrescription() == null ? null : o.getPrescription().getFilename(),
                o.getPaymentMethod(), o.getPaymentStatus(), o.getStatus(), o.isCancelled(), o.getCreatedAt(),
                o.getUser().getName(), o.getUser().getEmail());
    }
}