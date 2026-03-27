package com.example.orderservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTO representing the response from the Inventory Service.
 * This is the contract between our two microservices —
 * like an IS document type shared between webMethods packages.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryCheckResponse {
    private boolean allAvailable;
    private List<ItemAvailability> items;
    private String message;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemAvailability {
        private String productId;
        private String productName;
        private int requestedQuantity;
        private int availableQuantity;
        private boolean available;
        private BigDecimal unitPrice;
    }
}
