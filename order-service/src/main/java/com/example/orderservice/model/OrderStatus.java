package com.example.orderservice.model;

/**
 * Order lifecycle states — equivalent to a webMethods process model's
 * state transitions or a BPM workflow's step statuses.
 */
public enum OrderStatus {
    PENDING,      // Order received, not yet validated
    CONFIRMED,    // Inventory checked and confirmed
    PROCESSING,   // Being picked/packed
    SHIPPED,      // Dispatched to carrier
    DELIVERED,    // Confirmed delivery
    CANCELLED     // Cancelled at any point before shipping
}
