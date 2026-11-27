package com.omnistock.order.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.omnistock.order.client.InventoryClient;
import com.omnistock.order.entity.Order;
import com.omnistock.order.exception.ResourceNotFoundException;
import com.omnistock.order.repository.OrderRepository;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final InventoryClient inventoryClient;

    public OrderService(
            OrderRepository orderRepository,
            InventoryClient inventoryClient) {

        this.orderRepository = orderRepository;
        this.inventoryClient = inventoryClient;
    }

    public Order createOrder(Order order) {

        // Throws if the product has no stock record, stock is insufficient,
        // or inventory-service cannot be reached. In all of those cases the
        // order is NOT saved.
        inventoryClient.reduceStock(order.getProductId(), order.getQuantity());

        order.setId(null);
        order.setStatus("PLACED");

        return orderRepository.save(order);
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    public Order getOrderById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Order not found with id " + id));
    }
}
