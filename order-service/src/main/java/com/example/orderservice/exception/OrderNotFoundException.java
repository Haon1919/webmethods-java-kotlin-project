package com.example.orderservice.exception;

/**
 * Domain-specific exception for missing orders.
 *
 * In webMethods, you'd typically use ISRuntimeException or a custom
 * exception class extending ServiceException. Here, we extend RuntimeException
 * (unchecked) so it doesn't need to be declared in method signatures —
 * Spring's exception handler catches it globally.
 */
public class OrderNotFoundException extends RuntimeException {

    private final String orderId;

    public OrderNotFoundException(String orderId) {
        super("Order not found: " + orderId);
        this.orderId = orderId;
    }

    public String getOrderId() {
        return orderId;
    }
}
