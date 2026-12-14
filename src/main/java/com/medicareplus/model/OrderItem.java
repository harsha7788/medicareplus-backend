package com.medicareplus.model;

import jakarta.persistence.*;

@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private CustomerOrder order;

    private String medicineId;
    private String name;
    private int price;
    private int mrp;
    private int qty;
    private boolean rx;

    public OrderItem() {}

    public OrderItem(String medicineId, String name, int price, int mrp, int qty, boolean rx) {
        this.medicineId = medicineId;
        this.name = name;
        this.price = price;
        this.mrp = mrp;
        this.qty = qty;
        this.rx = rx;
    }

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public CustomerOrder getOrder() {
		return order;
	}

	public void setOrder(CustomerOrder order) {
		this.order = order;
	}

	public String getMedicineId() {
		return medicineId;
	}

	public void setMedicineId(String medicineId) {
		this.medicineId = medicineId;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public int getPrice() {
		return price;
	}

	public void setPrice(int price) {
		this.price = price;
	}

	public int getMrp() {
		return mrp;
	}

	public void setMrp(int mrp) {
		this.mrp = mrp;
	}

	public int getQty() {
		return qty;
	}

	public void setQty(int qty) {
		this.qty = qty;
	}

	public boolean isRx() {
		return rx;
	}

	public void setRx(boolean rx) {
		this.rx = rx;
	}

}