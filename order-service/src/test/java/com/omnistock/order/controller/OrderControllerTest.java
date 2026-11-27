package com.omnistock.order.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import com.omnistock.order.entity.Order;
import com.omnistock.order.exception.GlobalExceptionHandler;
import com.omnistock.order.exception.InsufficientStockException;
import com.omnistock.order.exception.ResourceNotFoundException;
import com.omnistock.order.exception.ServiceUnavailableException;
import com.omnistock.order.service.OrderService;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    private static final String VALID_BODY =
            "{\"productId\":100,\"quantity\":3,\"customerName\":\"Alice\"}";

    @Mock
    private OrderService orderService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new OrderController(orderService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createOrderReturns201() throws Exception {
        when(orderService.createOrder(any(Order.class)))
                .thenReturn(new Order(1L, 100L, 3, "Alice", "PLACED"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLACED"));
    }

    @Test
    void createOrderWithZeroQuantityReturns400() throws Exception {
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":100,\"quantity\":0,\"customerName\":\"Alice\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(orderService);
    }

    @Test
    void createOrderWithMissingCustomerReturns400() throws Exception {
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":100,\"quantity\":1}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(orderService);
    }

    @Test
    void createOrderWithMissingProductReturns400() throws Exception {
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1,\"customerName\":\"Alice\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(orderService);
    }

    @Test
    void createOrderReturns409WhenStockInsufficient() throws Exception {
        when(orderService.createOrder(any(Order.class)))
                .thenThrow(new InsufficientStockException("Insufficient stock for product 100"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void createOrderReturns404WhenProductHasNoInventory() throws Exception {
        when(orderService.createOrder(any(Order.class)))
                .thenThrow(new ResourceNotFoundException("No inventory found for product 100"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void createOrderReturns503WhenInventoryServiceDown() throws Exception {
        when(orderService.createOrder(any(Order.class)))
                .thenThrow(new ServiceUnavailableException("Inventory service is unavailable"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void getOrderReturns404WhenMissing() throws Exception {
        when(orderService.getOrderById(9L))
                .thenThrow(new ResourceNotFoundException("Order not found with id 9"));

        mockMvc.perform(get("/orders/9"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getOrderReturnsOrder() throws Exception {
        when(orderService.getOrderById(1L))
                .thenReturn(new Order(1L, 100L, 3, "Alice", "PLACED"));

        mockMvc.perform(get("/orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Alice"));
    }
}
