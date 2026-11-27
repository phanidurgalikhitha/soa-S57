package com.omnistock.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.omnistock.inventory.entity.Inventory;
import com.omnistock.inventory.exception.BadRequestException;
import com.omnistock.inventory.exception.DuplicateResourceException;
import com.omnistock.inventory.exception.InsufficientStockException;
import com.omnistock.inventory.exception.ResourceNotFoundException;
import com.omnistock.inventory.repository.InventoryRepository;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @InjectMocks
    private InventoryService inventoryService;

    private Inventory stock(int quantity) {
        return new Inventory(1L, 100L, "Main", quantity, 5);
    }

    // ---------- add ----------

    @Test
    void addInventorySavesNewRecord() {
        Inventory incoming = new Inventory(null, 100L, "Main", 50, 5);
        when(inventoryRepository.findByProductId(100L)).thenReturn(null);
        when(inventoryRepository.save(incoming)).thenReturn(incoming);

        assertEquals(50, inventoryService.addInventory(incoming).getQuantity());
    }

    @Test
    void addInventoryRejectsDuplicateProduct() {
        when(inventoryRepository.findByProductId(100L)).thenReturn(stock(10));

        assertThrows(DuplicateResourceException.class,
                () -> inventoryService.addInventory(new Inventory(null, 100L, "Main", 5, 1)));

        verify(inventoryRepository, never()).save(any());
    }

    // ---------- read / update / delete ----------

    @Test
    void getByIdThrowsWhenMissing() {
        when(inventoryRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> inventoryService.getInventoryById(9L));
    }

    @Test
    void updateChangesFields() {
        Inventory existing = stock(10);
        when(inventoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(inventoryRepository.save(existing)).thenReturn(existing);

        Inventory result = inventoryService.updateInventory(1L, new Inventory(null, 100L, "East", 99, 7));

        assertEquals("East", result.getWarehouse());
        assertEquals(99, result.getQuantity());
        assertEquals(7, result.getReorderLevel());
    }

    @Test
    void updateThrowsWhenMissing() {
        when(inventoryRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> inventoryService.updateInventory(9L, stock(1)));
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(inventoryRepository.existsById(9L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class,
                () -> inventoryService.deleteInventory(9L));

        verify(inventoryRepository, never()).deleteById(any());
    }

    @Test
    void deleteRemovesExistingRecord() {
        when(inventoryRepository.existsById(1L)).thenReturn(true);

        inventoryService.deleteInventory(1L);

        verify(inventoryRepository).deleteById(1L);
    }

    // ---------- reduce stock (called by order-service) ----------

    @Test
    void reduceQuantitySubtractsFromStock() {
        Inventory inv = stock(20);
        when(inventoryRepository.findByProductIdForUpdate(100L)).thenReturn(Optional.of(inv));
        when(inventoryRepository.save(inv)).thenReturn(inv);

        Inventory result = inventoryService.reduceQuantity(100L, 8);

        assertEquals(12, result.getQuantity());
    }

    @Test
    void reduceQuantityAllowsReducingToExactlyZero() {
        Inventory inv = stock(5);
        when(inventoryRepository.findByProductIdForUpdate(100L)).thenReturn(Optional.of(inv));
        when(inventoryRepository.save(inv)).thenReturn(inv);

        assertEquals(0, inventoryService.reduceQuantity(100L, 5).getQuantity());
    }

    @Test
    void reduceQuantityBelowReorderLevelStillSucceeds() {
        Inventory inv = stock(10); // reorder level is 5
        when(inventoryRepository.findByProductIdForUpdate(100L)).thenReturn(Optional.of(inv));
        when(inventoryRepository.save(inv)).thenReturn(inv);

        assertEquals(3, inventoryService.reduceQuantity(100L, 7).getQuantity());
    }

    @Test
    void reduceQuantityFailsWhenStockIsInsufficient() {
        Inventory inv = stock(3);
        when(inventoryRepository.findByProductIdForUpdate(100L)).thenReturn(Optional.of(inv));

        assertThrows(InsufficientStockException.class,
                () -> inventoryService.reduceQuantity(100L, 4));

        assertEquals(3, inv.getQuantity());
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void reduceQuantityFailsForUnknownProduct() {
        when(inventoryRepository.findByProductIdForUpdate(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> inventoryService.reduceQuantity(404L, 1));
    }

    @Test
    void reduceQuantityRejectsZeroOrNegativeQuantity() {
        assertThrows(BadRequestException.class, () -> inventoryService.reduceQuantity(100L, 0));
        assertThrows(BadRequestException.class, () -> inventoryService.reduceQuantity(100L, -2));
        assertThrows(BadRequestException.class, () -> inventoryService.reduceQuantity(100L, null));
    }
}
