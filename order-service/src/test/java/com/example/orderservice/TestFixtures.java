package com.example.orderservice;

import com.example.orderservice.dto.InventoryCheckResponse;
import com.example.orderservice.dto.OrderRequest;
import com.example.orderservice.dto.StatusUpdateRequest;
import com.example.orderservice.dto.TransformRequest;
import com.example.orderservice.model.Order;
import com.example.orderservice.model.OrderItem;
import com.example.orderservice.model.OrderStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Static factory methods for building test objects.
 *
 * Centralizing test data creation here keeps individual test classes clean
 * and makes it easy to evolve fixtures as the domain model changes.
 */
public final class TestFixtures {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private TestFixtures() {}

    // ── OrderRequest ──────────────────────────────────────────────────────────

    public static OrderRequest validOrderRequest() {
        OrderRequest request = new OrderRequest();
        request.setCustomerId("CUST-001");
        request.setCustomerEmail("alice@example.com");
        request.setShippingAddress("123 Main St, Springfield, IL 62701");
        request.setCurrency("USD");
        request.setNotes("Please leave at the door");
        request.setItems(List.of(orderItemRequest("PROD-001", 2)));
        return request;
    }

    public static OrderRequest orderRequestWithItems(String... productIds) {
        OrderRequest request = validOrderRequest();
        request.setItems(java.util.Arrays.stream(productIds)
                .map(id -> orderItemRequest(id, 1))
                .toList());
        return request;
    }

    public static OrderRequest.OrderItemRequest orderItemRequest(String productId, int qty) {
        return new OrderRequest.OrderItemRequest(productId, qty);
    }

    // ── Order (domain model) ──────────────────────────────────────────────────

    public static Order pendingOrder() {
        return Order.newOrder(
                "CUST-001",
                "alice@example.com",
                List.of(enrichedOrderItem("PROD-001", 2, new BigDecimal("149.99"))),
                "123 Main St",
                "USD"
        );
    }

    public static Order orderWithStatus(OrderStatus status) {
        Order order = pendingOrder();
        order.setStatus(status);
        return order;
    }

    // ── OrderItem ─────────────────────────────────────────────────────────────

    public static OrderItem enrichedOrderItem(String productId, int qty, BigDecimal unitPrice) {
        OrderItem item = OrderItem.builder()
                .productId(productId)
                .productName("Product " + productId)
                .quantity(qty)
                .unitPrice(unitPrice)
                .build();
        item.calculateLineTotal();
        return item;
    }

    public static OrderItem unenrichedOrderItem(String productId, int qty) {
        return OrderItem.builder()
                .productId(productId)
                .quantity(qty)
                .build();
    }

    // ── InventoryCheckResponse ────────────────────────────────────────────────

    public static InventoryCheckResponse allAvailableResponse(List<String> productIds) {
        List<InventoryCheckResponse.ItemAvailability> items = productIds.stream()
                .map(id -> new InventoryCheckResponse.ItemAvailability(
                        id,
                        "Product " + id,
                        1,
                        100,
                        true,
                        new BigDecimal("149.99")
                ))
                .toList();
        return new InventoryCheckResponse(true, items, "All items available");
    }

    public static InventoryCheckResponse unavailableResponse(String productId, int requested, int available) {
        InventoryCheckResponse.ItemAvailability item = new InventoryCheckResponse.ItemAvailability(
                productId, "Product " + productId, requested, available, false, BigDecimal.ZERO
        );
        return new InventoryCheckResponse(false, List.of(item), "Insufficient stock");
    }

    public static InventoryCheckResponse itemAvailability(String productId, int qty, boolean available) {
        InventoryCheckResponse.ItemAvailability avail = new InventoryCheckResponse.ItemAvailability(
                productId,
                "Product " + productId,
                qty,
                available ? qty + 50 : 0,
                available,
                new BigDecimal("149.99")
        );
        return new InventoryCheckResponse(available, List.of(avail), available ? "Available" : "Not available");
    }

    // ── StatusUpdateRequest ───────────────────────────────────────────────────

    public static StatusUpdateRequest statusUpdate(OrderStatus status) {
        return new StatusUpdateRequest(status, null);
    }

    public static StatusUpdateRequest statusUpdate(OrderStatus status, String reason) {
        return new StatusUpdateRequest(status, reason);
    }

    // ── TransformRequest ──────────────────────────────────────────────────────

    public static TransformRequest legacyToCanonicalRequest() {
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("cust_id", "CUST-001");
        payload.put("ord_date", "2024-01-15");
        payload.put("ship_to", "123 Main St");
        TransformRequest req = new TransformRequest();
        req.setSourceFormat("legacy");
        req.setTargetFormat("canonical");
        req.setPayload(payload);
        return req;
    }

    public static TransformRequest flatToCanonicalRequest() {
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("customer_id", "CUST-001");
        payload.put("customer_email", "alice@example.com");
        payload.put("street", "123 Main St");
        payload.put("city", "Springfield");
        payload.put("state", "IL");
        payload.put("zip", "62701");
        payload.put("country", "US");
        TransformRequest req = new TransformRequest();
        req.setSourceFormat("flat");
        req.setTargetFormat("canonical");
        req.setPayload(payload);
        return req;
    }

    public static TransformRequest canonicalToEnrichedRequest() {
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("customerId", "CUST-001");
        payload.put("orderDate", "2024-01-15");
        payload.put("_format", "canonical");
        TransformRequest req = new TransformRequest();
        req.setSourceFormat("canonical");
        req.setTargetFormat("enriched");
        req.setPayload(payload);
        return req;
    }

    public static TransformRequest unknownFormatRequest() {
        ObjectNode payload = MAPPER.createObjectNode();
        payload.put("someField", "someValue");
        TransformRequest req = new TransformRequest();
        req.setSourceFormat("erp");
        req.setTargetFormat("legacy");
        req.setPayload(payload);
        return req;
    }

    // ── JSON helpers ─────────────────────────────────────────────────────────

    public static String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize object to JSON", e);
        }
    }

    public static ObjectMapper objectMapper() {
        return MAPPER;
    }
}
