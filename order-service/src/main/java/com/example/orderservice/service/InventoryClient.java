package com.example.orderservice.service;

import com.example.orderservice.dto.InventoryCheckResponse;
import com.example.orderservice.exception.InventoryException;
import com.example.orderservice.model.OrderItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * HTTP client for the Inventory Service.
 *
 * In webMethods, outbound HTTP calls are made via:
 *   - pub.client:http (built-in HTTP client service)
 *   - HTTP adapter connections
 *   - REST API descriptors
 *
 * Here, we use Spring's WebClient — a non-blocking, reactive HTTP client.
 * The .block() calls at the end convert async to synchronous, making it
 * easier to understand if you're new to reactive programming.
 *
 * For full async behavior (like webMethods publish/subscribe),
 * you'd keep it reactive and return Mono<> or Flux<>.
 */
@Service
public class InventoryClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

    private final WebClient webClient;

    @Value("${integration.inventory-service.timeout-seconds:10}")
    private int timeoutSeconds;

    public InventoryClient(WebClient inventoryWebClient) {
        this.webClient = inventoryWebClient;
    }

    /**
     * Validates that all order items are available in inventory.
     * Calls POST /inventory/validate with product IDs and quantities.
     *
     * This is analogous to calling a webMethods service via HTTP invoke:
     *   invoke inventoryPackage:checkInventory
     *   input: productIds, quantities
     *   output: availabilityStatus
     */
    public InventoryCheckResponse checkInventory(List<OrderItem> items) {
        log.info("Checking inventory for {} items", items.size());

        // Build the request body
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("items", items.stream()
                .map(item -> Map.of(
                        "productId", item.getProductId(),
                        "quantity", item.getQuantity()
                ))
                .collect(Collectors.toList()));

        try {
            InventoryCheckResponse response = webClient
                    .post()
                    .uri("/inventory/validate")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(InventoryCheckResponse.class)
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .block();

            if (response == null) {
                throw new InventoryException("Empty response from inventory service");
            }

            log.info("Inventory check complete. All available: {}", response.isAllAvailable());
            return response;

        } catch (WebClientResponseException e) {
            log.error("Inventory service HTTP error: {} - {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new InventoryException("Inventory service returned error: " + e.getStatusCode());
        } catch (Exception e) {
            if (e instanceof InventoryException) throw (InventoryException) e;
            log.error("Failed to reach inventory service: {}", e.getMessage());
            throw new InventoryException("Could not connect to inventory service: " + e.getMessage());
        }
    }

    /**
     * Fetches product details for a single product.
     * Used to enrich order items with pricing and names.
     */
    public InventoryCheckResponse.ItemAvailability getProductDetails(String productId) {
        log.debug("Fetching product details for: {}", productId);

        try {
            return webClient
                    .get()
                    .uri("/inventory/{productId}", productId)
                    .retrieve()
                    .bodyToMono(InventoryCheckResponse.ItemAvailability.class)
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .block();
        } catch (WebClientResponseException.NotFound e) {
            log.warn("Product not found in inventory: {}", productId);
            return null;
        } catch (Exception e) {
            log.error("Error fetching product {}: {}", productId, e.getMessage());
            return null;
        }
    }
}
