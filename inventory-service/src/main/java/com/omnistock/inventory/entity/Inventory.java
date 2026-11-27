package com.omnistock.inventory.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

@Entity
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "productId is required")
    private Long productId;

    @NotBlank(message = "warehouse is required")
    private String warehouse;

    @NotNull(message = "quantity is required")
    @PositiveOrZero(message = "quantity must not be negative")
    private Integer quantity;

    @NotNull(message = "reorderLevel is required")
    @PositiveOrZero(message = "reorderLevel must not be negative")
    private Integer reorderLevel;

    public Inventory() {
    }

    public Inventory(Long id, Long productId, String warehouse,
                     Integer quantity, Integer reorderLevel) {
        this.id = id;
        this.productId = productId;
        this.warehouse = warehouse;
        this.quantity = quantity;
        this.reorderLevel = reorderLevel;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getWarehouse() {
        return warehouse;
    }

    public void setWarehouse(String warehouse) {
        this.warehouse = warehouse;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public Integer getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(Integer reorderLevel) {
        this.reorderLevel = reorderLevel;
    }
}