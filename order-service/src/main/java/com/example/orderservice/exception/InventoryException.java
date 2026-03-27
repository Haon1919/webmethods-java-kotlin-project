package com.example.orderservice.exception;

/**
 * Exception thrown when inventory service calls fail or return insufficient stock.
 * Equivalent to handling a webMethods adapter fault or HTTP connector fault.
 */
public class InventoryException extends RuntimeException {

    private final String productId;
    private final int requested;
    private final int available;

    public InventoryException(String message) {
        super(message);
        this.productId = null;
        this.requested = 0;
        this.available = 0;
    }

    public InventoryException(String productId, int requested, int available) {
        super(String.format(
            "Insufficient inventory for product %s: requested %d, available %d",
            productId, requested, available
        ));
        this.productId = productId;
        this.requested = requested;
        this.available = available;
    }

    public String getProductId() { return productId; }
    public int getRequested() { return requested; }
    public int getAvailable() { return available; }
}
