package com.medicareplus.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "medicines")
public class Medicine {

    @Id
    private String id;

    @Column(nullable = false) private String name;
    @Column(nullable = false) private String generic;
    @Column(nullable = false) private String category;
    @Column(nullable = false) private String manufacturer;
    @Column(nullable = false) private String pack;

    private int price;
    private int mrp;
    private int stock;
    private boolean rx;

    @Column(length = 1000)
    private String description;

    @Convert(converter = StringListConverter.class)
    @Column(length = 1000)
    private List<String> uses = new ArrayList<>();

    @Column(length = 500)
    private String dosage;

    @Convert(converter = StringListConverter.class)
    @Column(length = 1000)
    private List<String> sideEffects = new ArrayList<>();

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getGeneric() {
		return generic;
	}

	public void setGeneric(String generic) {
		this.generic = generic;
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	public String getManufacturer() {
		return manufacturer;
	}

	public void setManufacturer(String manufacturer) {
		this.manufacturer = manufacturer;
	}

	public String getPack() {
		return pack;
	}

	public void setPack(String pack) {
		this.pack = pack;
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

	public int getStock() {
		return stock;
	}

	public void setStock(int stock) {
		this.stock = stock;
	}

	public boolean isRx() {
		return rx;
	}

	public void setRx(boolean rx) {
		this.rx = rx;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public List<String> getUses() {
		return uses;
	}

	public void setUses(List<String> uses) {
		this.uses = uses;
	}

	public String getDosage() {
		return dosage;
	}

	public void setDosage(String dosage) {
		this.dosage = dosage;
	}

	public List<String> getSideEffects() {
		return sideEffects;
	}

	public void setSideEffects(List<String> sideEffects) {
		this.sideEffects = sideEffects;
	}

}