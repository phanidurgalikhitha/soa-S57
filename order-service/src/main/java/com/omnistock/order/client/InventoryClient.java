package com.omnistock.order.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import com.omnistock.order.exception.InsufficientStockException;
import com.omnistock.order.exception.ResourceNotFoundException;
import com.omnistock.order.exception.ServiceUnavailableException;

@Component
public class InventoryClient {

    private final RestClient restClient;
    private final String baseUrl;

    public InventoryClient(
            @LoadBalanced RestClient.Builder restClientBuilder,
            @Value("${inventory.service.url:http://inventory-service}") String baseUrl) {

        this.restClient = restClientBuilder.build();
        this.baseUrl = baseUrl;
    }

    public void reduceStock(Long productId, Integer quantity) {

        try {
            restClient.put()
                    .uri(baseUrl + "/inventory/reduce/{productId}/{quantity}",
                            productId, quantity)
                    .retrieve()
                    .toBodilessEntity();

        } catch (HttpClientErrorException e) {

            int status = e.getStatusCode().value();

            if (status == 404) {
                throw new ResourceNotFoundException(
                        "No inventory found for product " + productId);
            }

            if (status == 409) {
                throw new InsufficientStockException(
                        "Insufficient stock for product " + productId
                        + " (requested " + quantity + ")");
            }

            throw new ServiceUnavailableException(
                    "Inventory service rejected the request (HTTP " + status + ")");

        } catch (Exception e) {

            throw new ServiceUnavailableException(
                    "Inventory service is unavailable. Order was not created.");
        }
    }
}