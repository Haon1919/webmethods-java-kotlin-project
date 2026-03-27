package com.example.orderservice.dto;

import com.example.orderservice.model.Order;
import com.example.orderservice.model.OrderItem;
import com.example.orderservice.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Outbound DTO for order responses.
 *
 * Separating the Request/Response DTOs from the domain model is a key pattern —
 * in webMethods, you'd often have different input/output document types for a service
 * to decouple your internal representation from your API contract.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderResponse {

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
    private String message;

    /**
     * Converts domain model to response DTO.
     * In webMethods, this would be a map step or a transformer service
     * that moves fields from one IData to another.
     */
    public static OrderResponse from(Order order) {
        return OrderResponse.builder()
                .orderId(order.getOrderId())
                .customerId(order.getCustomerId())
                .customerEmail(order.getCustomerEmail())
                .items(order.getItems())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .currency(order.getCurrency())
                .shippingAddress(order.getShippingAddress())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .notes(order.getNotes())
                .build();
    }

    public static OrderResponse from(Order order, String message) {
        OrderResponse response = from(order);
        response.setMessage(message);
        return response;
    }
}
