package com.omnistock.inventory.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.omnistock.inventory.entity.Inventory;
import com.omnistock.inventory.exception.BadRequestException;
import com.omnistock.inventory.exception.DuplicateResourceException;
import com.omnistock.inventory.exception.GlobalExceptionHandler;
import com.omnistock.inventory.exception.InsufficientStockException;
import com.omnistock.inventory.exception.ResourceNotFoundException;
import com.omnistock.inventory.service.InventoryService;

@ExtendWith(MockitoExtension.class)
class InventoryControllerTest {

    private static final String VALID_BODY =
            "{\"productId\":100,\"warehouse\":\"Main\",\"quantity\":50,\"reorderLevel\":5}";

    @Mock
    private InventoryService inventoryService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new InventoryController(inventoryService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void addInventoryReturns201() throws Exception {
        when(inventoryService.addInventory(any(Inventory.class)))
                .thenReturn(new Inventory(1L, 100L, "Main", 50, 5));

        mockMvc.perform(post("/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity").value(50));
    }

    @Test
    void addInventoryWithNegativeQuantityReturns400() throws Exception {
        mockMvc.perform(post("/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":100,\"warehouse\":\"Main\",\"quantity\":-1,\"reorderLevel\":5}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(inventoryService);
    }

    @Test
    void addInventoryWithMissingProductIdReturns400() throws Exception {
        mockMvc.perform(post("/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"warehouse\":\"Main\",\"quantity\":5,\"reorderLevel\":1}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(inventoryService);
    }

    @Test
    void addDuplicateInventoryReturns409() throws Exception {
        when(inventoryService.addInventory(any(Inventory.class)))
                .thenThrow(new DuplicateResourceException("Inventory already exists for product 100"));

        mockMvc.perform(post("/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isConflict());
    }

    @Test
    void getByIdReturns404WhenMissing() throws Exception {
        when(inventoryService.getInventoryById(9L))
                .thenThrow(new ResourceNotFoundException("Inventory not found with id 9"));

        mockMvc.perform(get("/inventory/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void reduceStockReturnsUpdatedInventory() throws Exception {
        when(inventoryService.reduceQuantity(100L, 5))
                .thenReturn(new Inventory(1L, 100L, "Main", 45, 5));

        mockMvc.perform(put("/inventory/reduce/100/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(45));
    }

    @Test
    void reduceStockReturns409WhenInsufficient() throws Exception {
        when(inventoryService.reduceQuantity(100L, 500))
                .thenThrow(new InsufficientStockException("Insufficient stock for product 100"));

        mockMvc.perform(put("/inventory/reduce/100/500"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void reduceStockReturns404ForUnknownProduct() throws Exception {
        when(inventoryService.reduceQuantity(404L, 1))
                .thenThrow(new ResourceNotFoundException("No inventory found for product 404"));

        mockMvc.perform(put("/inventory/reduce/404/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void reduceStockReturns400ForInvalidQuantity() throws Exception {
        when(inventoryService.reduceQuantity(100L, 0))
                .thenThrow(new BadRequestException("Quantity must be greater than zero"));

        mockMvc.perform(put("/inventory/reduce/100/0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reduceStockWithNonNumericQuantityReturns400() throws Exception {
        mockMvc.perform(put("/inventory/reduce/100/abc"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(inventoryService);
    }
}
