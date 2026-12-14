package com.medicareplus.service;

import com.medicareplus.dto.OrderDto;
import com.medicareplus.dto.OrderRequest;
import com.medicareplus.exception.ApiException;
import com.medicareplus.model.*;
import com.medicareplus.repository.*;
import com.medicareplus.security.AuthUser;
import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    public static final List<String> STEPS = List.of("Placed", "Confirmed", "Packed", "Shipped", "Delivered");
    private static final int FREE_DELIVERY_FROM = 499;
    private static final int DELIVERY_FEE = 40;

    private final OrderRepository orders;
    private final MedicineRepository medicines;
    private final PrescriptionRepository prescriptions;
    private final UserRepository users;
    private final SecureRandom random = new SecureRandom();

    public OrderService(OrderRepository orders, MedicineRepository medicines,
                        PrescriptionRepository prescriptions, UserRepository users) {
        this.orders = orders;
        this.medicines = medicines;
        this.prescriptions = prescriptions;
        this.users = users;
    }

    // Places the order. If anything fails, MySQL undoes everything (including stock).
    @Transactional
    public String placeOrder(AuthUser me, OrderRequest req) {
        String method = req.paymentMethod();
        if (!"online".equals(method) && !"cod".equals(method)) throw new ApiException(400, "Choose a payment method.");
        Address address = validateAddress(req.address());

        // Add up quantities, in case the same medicine appears twice
        Map<String, Integer> wanted = new LinkedHashMap<>();
        if (req.items() != null) {
            for (OrderRequest.Item it : req.items()) {
                if (it.id() == null || it.qty() == null || it.qty() < 1 || it.qty() > 50) {
                    throw new ApiException(400, "Invalid item quantity.");
                }
                wanted.merge(it.id(), it.qty(), Integer::sum);
            }
        }
        if (wanted.isEmpty()) throw new ApiException(400, "Your cart is empty.");

        CustomerOrder order = new CustomerOrder();
        order.setId(String.format("ORD%07d%03d", System.currentTimeMillis() % 10_000_000, random.nextInt(1000)));
        order.setUser(users.getReferenceById(me.id()));
        order.setAddress(address);

        for (Map.Entry<String, Integer> e : wanted.entrySet()) {
            int updated = medicines.decreaseStock(e.getKey(), e.getValue()); // 1 = done, 0 = not enough
            Medicine m = medicines.findById(e.getKey())
                    .orElseThrow(() -> new ApiException(400, "A medicine in your cart no longer exists."));
            if (updated == 0) {
                throw new ApiException(409, m.getStock() > 0
                        ? "Only " + m.getStock() + " left of " + m.getName() + ". Please reduce the quantity."
                        : m.getName() + " just went out of stock.");
            }
            // Price comes from the DATABASE, never from the browser
            order.addItem(new OrderItem(m.getId(), m.getName(), m.getPrice(), m.getMrp(), e.getValue(), m.isRx()));
        }

        boolean needsRx = order.getItems().stream().anyMatch(OrderItem::isRx);
        order.setNeedsRx(needsRx);
        if (needsRx) {
            Prescription p = req.prescriptionId() == null ? null
                    : prescriptions.findByIdAndUserId(req.prescriptionId(), me.id()).orElse(null);
            if (p == null) throw new ApiException(400, "Please upload a prescription for the Rx medicines in your cart.");
            order.setPrescription(p);
        }

        int subtotal = 0, savings = 0;
        for (OrderItem i : order.getItems()) {
            subtotal += i.getPrice() * i.getQty();
            savings += (i.getMrp() - i.getPrice()) * i.getQty();
        }
        int delivery = subtotal >= FREE_DELIVERY_FROM ? 0 : DELIVERY_FEE;
        order.setSubtotal(subtotal);
        order.setSavings(savings);
        order.setDelivery(delivery);
        order.setTotal(subtotal + delivery);
        order.setPaymentMethod(method);
        order.setPaymentStatus("cod".equals(method) ? "Pay on delivery" : "Pending");
        orders.save(order);
        return order.getId();
    }

    @Transactional(readOnly = true)
    public OrderDto getOrder(String id) {
        return OrderDto.from(orders.findById(id).orElseThrow(() -> new ApiException(404, "Order not found.")));
    }

    // Customers can only see their own orders
    @Transactional(readOnly = true)
    public OrderDto getOwnOrder(AuthUser me, String id) {
        CustomerOrder o = orders.findById(id).orElse(null);
        if (o == null || !o.getUser().getId().equals(me.id())) throw new ApiException(404, "Order not found.");
        return OrderDto.from(o);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> myOrders(Long userId) {
        return orders.findByUserIdOrderByCreatedAtDesc(userId).stream().map(OrderDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderDto> recentOrders(Long userId) {
        return orders.findTop5ByUserIdOrderByCreatedAtDesc(userId).stream().map(OrderDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderDto> allOrders() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(OrderDto::from).toList();
    }

    // Cancel and put the stock back. by == null means the system is cancelling.
    @Transactional
    public void cancel(String id, AuthUser by) {
        CustomerOrder o = orders.findByIdForUpdate(id).orElseThrow(() -> new ApiException(404, "Order not found."));
        if (by != null && !by.isAdmin() && !o.getUser().getId().equals(by.id())) {
            throw new ApiException(404, "Order not found.");
        }
        if (o.isCancelled()) throw new ApiException(400, "This order is already cancelled.");
        if (o.getStatus() >= 3) throw new ApiException(400, "This order has already shipped and cannot be cancelled.");

        for (OrderItem i : o.getItems()) medicines.increaseStock(i.getMedicineId(), i.getQty());
        if ("Paid".equals(o.getPaymentStatus())) o.setPaymentStatus("Refund due");
        else if ("Pending".equals(o.getPaymentStatus())) o.setPaymentStatus("Not paid");
        o.setCancelled(true);
    }

    // Admin moves the order to the next step
    @Transactional
    public void advance(String id) {
        CustomerOrder o = orders.findByIdForUpdate(id).orElseThrow(() -> new ApiException(404, "Order not found."));
        if (o.isCancelled()) throw new ApiException(400, "This order is cancelled.");
        if (o.getStatus() >= STEPS.size() - 1) throw new ApiException(400, "This order is already delivered.");
        if ("online".equals(o.getPaymentMethod()) && !"Paid".equals(o.getPaymentStatus())) {
            throw new ApiException(400, "Waiting for the customer to complete payment.");
        }
        if (o.getStatus() == 0 && o.isNeedsRx() && o.getPrescription() == null) {
            throw new ApiException(400, "Prescription missing.");
        }
        o.setStatus(o.getStatus() + 1);
        if (o.getStatus() == STEPS.size() - 1 && "cod".equals(o.getPaymentMethod())) o.setPaymentStatus("Paid (cash)");
    }

    // Used later for payments
    @Transactional
    public void setGatewayOrderId(String id, String gatewayOrderId) {
        orders.findById(id).ifPresent(o -> o.setRazorpayOrderId(gatewayOrderId));
    }

    // Used later for payments
    @Transactional
    public void markPaid(AuthUser me, String id, String expectedGatewayOrderId, String paymentId) {
        CustomerOrder o = orders.findByIdForUpdate(id).orElse(null);
        if (o == null || !o.getUser().getId().equals(me.id())) throw new ApiException(404, "Order not found.");
        if (o.isCancelled()) throw new ApiException(400, "This order was cancelled.");
        if ("Paid".equals(o.getPaymentStatus())) return;
        if (!"online".equals(o.getPaymentMethod()) || !"Pending".equals(o.getPaymentStatus())) {
            throw new ApiException(400, "This order does not need online payment.");
        }
        if (expectedGatewayOrderId != null && !expectedGatewayOrderId.equals(o.getRazorpayOrderId())) {
            throw new ApiException(400, "Payment could not be verified.");
        }
        o.setPaymentStatus("Paid");
        o.setRazorpayPaymentId(paymentId);
    }

    private Address validateAddress(Address a) {
        if (a == null || isBlank(a.getName()) || isBlank(a.getLine()) || isBlank(a.getCity())) {
            throw new ApiException(400, "Please complete the delivery address.");
        }
        if (a.getPhone() == null || !a.getPhone().trim().matches("\\d{10}")) {
            throw new ApiException(400, "Please enter a valid 10-digit phone number.");
        }
        if (a.getPincode() == null || !a.getPincode().trim().matches("\\d{6}")) {
            throw new ApiException(400, "Please enter a valid 6-digit pincode.");
        }
        return a;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}