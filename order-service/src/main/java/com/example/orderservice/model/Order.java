package com.example.orderservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Core Order domain model.
 *
 * In webMethods, you'd typically represent this as an IS Document Type (IData).
 * Here it's a plain Java object (POJO) — Jackson serializes/deserializes it
 * to/from JSON automatically, similar to how webMethods maps IData to/from
 * JSON content handlers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    private String orderId;
    private String customerId;
    private String customerEmail;
    private List<OrderItem> items;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private String currency;
    private String shippingAddress;
    private Instant createdAt;
    private Instant updatedAt;
    private String notes;

    /**
     * Factory method — creates a new Order with generated ID and timestamps.
     * In webMethods, you'd use pub.string:concat and pub.date:getCurrentDate
     * flow steps. Here it's plain Java.
     */
    public static Order newOrder(String customerId, String customerEmail,
                                  List<OrderItem> items, String shippingAddress,
                                  String currency) {
        String orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();

        BigDecimal total = items.stream()
                .map(item -> {
                    item.calculateLineTotal();
                    return item.getLineTotal();
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return Order.builder()
                .orderId(orderId)
                .customerId(customerId)
                .customerEmail(customerEmail)
                .items(items)
                .status(OrderStatus.PENDING)
                .totalAmount(total)
                .currency(currency != null ? currency : "USD")
                .shippingAddress(shippingAddress)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
