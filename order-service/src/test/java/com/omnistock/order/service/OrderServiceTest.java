package com.omnistock.order.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.omnistock.order.client.InventoryClient;
import com.omnistock.order.entity.Order;
import com.omnistock.order.exception.InsufficientStockException;
import com.omnistock.order.exception.ResourceNotFoundException;
import com.omnistock.order.exception.ServiceUnavailableException;
import com.omnistock.order.repository.OrderRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private InventoryClient inventoryClient;

    @InjectMocks
    private OrderService orderService;

    @Test
    void createOrderReducesStockAndSavesPlacedOrder() {
        Order incoming = new Order(77L, 100L, 3, "Alice", "SOMETHING");
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order saved = orderService.createOrder(incoming);

        verify(inventoryClient).reduceStock(100L, 3);

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        assertEquals("PLACED", captor.getValue().getStatus());
        assertNull(captor.getValue().getId(), "client-supplied id must be ignored");
        assertEquals("PLACED", saved.getStatus());
    }

    @Test
    void createOrderIsNotSavedWhenStockIsInsufficient() {
        doThrow(new InsufficientStockException("Insufficient stock"))
                .when(inventoryClient).reduceStock(100L, 999);

        assertThrows(InsufficientStockException.class,
                () -> orderService.createOrder(new Order(null, 100L, 999, "Alice", null)));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrderIsNotSavedWhenProductHasNoInventory() {
        doThrow(new ResourceNotFoundException("No inventory found for product 404"))
                .when(inventoryClient).reduceStock(404L, 1);

        assertThrows(ResourceNotFoundException.class,
                () -> orderService.createOrder(new Order(null, 404L, 1, "Alice", null)));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrderIsNotSavedWhenInventoryServiceIsDown() {
        doThrow(new ServiceUnavailableException("Inventory service is unavailable"))
                .when(inventoryClient).reduceStock(100L, 1);

        assertThrows(ServiceUnavailableException.class,
                () -> orderService.createOrder(new Order(null, 100L, 1, "Alice", null)));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void getAllOrdersReturnsList() {
        when(orderRepository.findAll())
                .thenReturn(List.of(new Order(1L, 100L, 1, "Alice", "PLACED")));

        assertEquals(1, orderService.getAllOrders().size());
    }

    @Test
    void getOrderByIdReturnsOrder() {
        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(new Order(1L, 100L, 1, "Alice", "PLACED")));

        assertEquals("Alice", orderService.getOrderById(1L).getCustomerName());
    }

    @Test
    void getOrderByIdThrowsWhenMissing() {
        when(orderRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> orderService.getOrderById(9L));
    }
}
