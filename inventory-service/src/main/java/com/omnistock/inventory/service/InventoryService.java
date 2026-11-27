package com.omnistock.inventory.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.omnistock.inventory.entity.Inventory;
import com.omnistock.inventory.exception.BadRequestException;
import com.omnistock.inventory.exception.DuplicateResourceException;
import com.omnistock.inventory.exception.InsufficientStockException;
import com.omnistock.inventory.exception.ResourceNotFoundException;
import com.omnistock.inventory.repository.InventoryRepository;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventoryRepository;

    public InventoryService(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    public Inventory addInventory(Inventory inventory) {

        if (inventoryRepository.findByProductId(inventory.getProductId()) != null) {
            throw new DuplicateResourceException(
                    "Inventory already exists for product " + inventory.getProductId());
        }

        inventory.setId(null);
        return inventoryRepository.save(inventory);
    }

    public List<Inventory> getAllInventory() {
        return inventoryRepository.findAll();
    }

    public Inventory getInventoryById(Long id) {
        return inventoryRepository.findById(id)
                .orElseThrow(() -> notFound(id));
    }

    public Inventory updateInventory(Long id, Inventory inventory) {

        Inventory existingInventory = inventoryRepository.findById(id)
                .orElseThrow(() -> notFound(id));

        existingInventory.setProductId(inventory.getProductId());
        existingInventory.setWarehouse(inventory.getWarehouse());
        existingInventory.setQuantity(inventory.getQuantity());
        existingInventory.setReorderLevel(inventory.getReorderLevel());

        return inventoryRepository.save(existingInventory);
    }

    /**
     * Reduces stock for a product. Throws instead of returning null so the
     * caller (order-service) can tell success from failure.
     */
    @Transactional
    public Inventory reduceQuantity(Long productId, Integer quantity) {

        if (quantity == null || quantity <= 0) {
            throw new BadRequestException("Quantity must be greater than zero");
        }

        Inventory inventory = inventoryRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No inventory found for product " + productId));

        if (inventory.getQuantity() < quantity) {
            throw new InsufficientStockException(
                    "Insufficient stock for product " + productId
                    + ": requested " + quantity
                    + ", available " + inventory.getQuantity());
        }

        int newQuantity = inventory.getQuantity() - quantity;
        inventory.setQuantity(newQuantity);

        Inventory updatedInventory = inventoryRepository.save(inventory);

        if (newQuantity <= inventory.getReorderLevel()) {
            log.warn("LOW STOCK ALERT: product {} in warehouse {} has only {} items remaining",
                    productId, inventory.getWarehouse(), newQuantity);
        }

        return updatedInventory;
    }

    public void deleteInventory(Long id) {
        if (!inventoryRepository.existsById(id)) {
            throw notFound(id);
        }
        inventoryRepository.deleteById(id);
    }

    private ResourceNotFoundException notFound(Long id) {
        return new ResourceNotFoundException("Inventory not found with id " + id);
    }
}
