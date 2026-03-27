package com.example.orderservice.service;

import com.example.orderservice.dto.InventoryCheckResponse;
import com.example.orderservice.dto.OrderRequest;
import com.example.orderservice.dto.OrderResponse;
import com.example.orderservice.dto.StatusUpdateRequest;
import com.example.orderservice.dto.TransformRequest;
import com.example.orderservice.dto.TransformResponse;
import com.example.orderservice.exception.InventoryException;
import com.example.orderservice.exception.OrderNotFoundException;
import com.example.orderservice.model.Order;
import com.example.orderservice.model.OrderItem;
import com.example.orderservice.model.OrderStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Core Order business logic service.
 *
 * In webMethods, this is equivalent to a service in your IS package —
 * the layer that contains the actual business logic (not the HTTP endpoint).
 *
 * Separation of concerns:
 *   Controller  → handles HTTP request/response (like IS service endpoint config)
 *   Service     → business logic (like IS flow/Java service implementation)
 *   Client      → outbound integration calls (like IS adapter calls)
 *
 * Using ConcurrentHashMap as in-memory store — no database needed to run.
 * In production, this would be JPA/Repository calling a real database.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    // In-memory store (thread-safe) — replace with JPA Repository in production
    private final Map<String, Order> orderStore = new ConcurrentHashMap<>();

    // Valid status transitions (business rules)
    private static final Map<OrderStatus, Set<OrderStatus>> VALID_TRANSITIONS = Map.of(
            OrderStatus.PENDING,     Set.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
            OrderStatus.CONFIRMED,   Set.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED),
            OrderStatus.PROCESSING,  Set.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED),
            OrderStatus.SHIPPED,     Set.of(OrderStatus.DELIVERED),
            OrderStatus.DELIVERED,   Set.of(),
            OrderStatus.CANCELLED,   Set.of()
    );

    private final InventoryClient inventoryClient;
    private final ObjectMapper objectMapper;

    public OrderService(InventoryClient inventoryClient, ObjectMapper objectMapper) {
        this.inventoryClient = inventoryClient;
        this.objectMapper = objectMapper;
    }

    /**
     * Creates a new order — the main integration flow.
     *
     * webMethods equivalent:
     *   1. Validate input (validatePipeline)
     *   2. Call inventory service (HTTP invoke)
     *   3. Enrich data (map step)
     *   4. Store the order (adapter step or JDBC service)
     *   5. Return response (map to output document)
     */
    public OrderResponse createOrder(OrderRequest request) {
        log.info("Creating order for customer: {}", request.getCustomerId());

        // Step 1: Build preliminary order items (without prices — we'll get those from inventory)
        List<OrderItem> preliminaryItems = request.getItems().stream()
                .map(itemReq -> OrderItem.builder()
                        .productId(itemReq.getProductId())
                        .quantity(itemReq.getQuantity())
                        .build())
                .collect(Collectors.toList());

        // Step 2: Check inventory and enrich items with pricing/product details
        // (This calls the Kotlin inventory-service)
        InventoryCheckResponse inventoryCheck = inventoryClient.checkInventory(preliminaryItems);

        if (!inventoryCheck.isAllAvailable()) {
            // Find the first unavailable item and throw a meaningful error
            inventoryCheck.getItems().stream()
                    .filter(item -> !item.isAvailable())
                    .findFirst()
                    .ifPresent(item -> {
                        throw new InventoryException(
                                item.getProductId(),
                                item.getRequestedQuantity(),
                                item.getAvailableQuantity()
                        );
                    });
        }

        // Step 3: Enrich order items with product names and prices from inventory response
        List<OrderItem> enrichedItems = enrichOrderItems(preliminaryItems, inventoryCheck);

        // Step 4: Create domain object
        Order order = Order.newOrder(
                request.getCustomerId(),
                request.getCustomerEmail(),
                enrichedItems,
                request.getShippingAddress(),
                request.getCurrency()
        );

        if (request.getNotes() != null) {
            order.setNotes(request.getNotes());
        }

        // Step 5: Persist (in-memory for this demo)
        orderStore.put(order.getOrderId(), order);

        log.info("Order created successfully: {} for customer: {} total: {} {}",
                order.getOrderId(), order.getCustomerId(),
                order.getTotalAmount(), order.getCurrency());

        return OrderResponse.from(order, "Order created successfully");
    }

    /**
     * Retrieves an order by ID.
     * Throws OrderNotFoundException if not found — handled by GlobalExceptionHandler.
     */
    public OrderResponse getOrder(String orderId) {
        log.debug("Retrieving order: {}", orderId);
        Order order = findOrderOrThrow(orderId);
        return OrderResponse.from(order);
    }

    /**
     * Lists all orders, optionally filtered by customer ID.
     */
    public List<OrderResponse> listOrders(String customerId) {
        Collection<Order> orders = orderStore.values();

        return orders.stream()
                .filter(o -> customerId == null || customerId.equals(o.getCustomerId()))
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(OrderResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * Updates an order's status with business rule validation.
     *
     * In webMethods, you'd use a branch/switch flow step to validate
     * the state transition, then update the document.
     */
    public OrderResponse updateOrderStatus(String orderId, StatusUpdateRequest request) {
        log.info("Updating order {} status to {}", orderId, request.getStatus());

        Order order = findOrderOrThrow(orderId);
        OrderStatus currentStatus = order.getStatus();
        OrderStatus newStatus = request.getStatus();

        // Validate the state transition
        Set<OrderStatus> allowedNext = VALID_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowedNext.contains(newStatus)) {
            throw new IllegalStateException(String.format(
                    "Cannot transition order %s from %s to %s. Allowed transitions: %s",
                    orderId, currentStatus, newStatus, allowedNext
            ));
        }

        order.setStatus(newStatus);
        order.setUpdatedAt(Instant.now());
        if (request.getReason() != null) {
            String existingNotes = order.getNotes() != null ? order.getNotes() + " | " : "";
            order.setNotes(existingNotes + "Status change reason: " + request.getReason());
        }

        orderStore.put(orderId, order);

        log.info("Order {} status updated: {} → {}", orderId, currentStatus, newStatus);
        return OrderResponse.from(order, String.format("Order status updated to %s", newStatus));
    }

    /**
     * Document transformation service — maps one JSON format to another.
     *
     * This simulates webMethods' core transformation capability:
     * - In webMethods, you'd use a Transformer or map step to move fields
     *   from input to output document types.
     * - Here, Jackson's ObjectMapper reads the incoming JSON as a JsonNode
     *   tree, and we rewrite it into a canonical format.
     *
     * Real-world use: normalizing ERP purchase orders, converting legacy
     * XML-to-JSON formats, canonical data model mapping.
     */
    public TransformResponse transformDocument(TransformRequest request) {
        log.info("Transforming document from {} to {}", request.getSourceFormat(), request.getTargetFormat());

        List<String> appliedTransformations = new ArrayList<>();
        JsonNode transformed;

        try {
            String sourceFormat = request.getSourceFormat().toLowerCase();
            String targetFormat = request.getTargetFormat().toLowerCase();

            // Route to appropriate transformer based on format pair
            // In webMethods: this is like a branch step on a format discriminator
            if ("legacy".equals(sourceFormat) && "canonical".equals(targetFormat)) {
                transformed = transformLegacyToCanonical(request.getPayload(), appliedTransformations);
            } else if ("flat".equals(sourceFormat) && "canonical".equals(targetFormat)) {
                transformed = transformFlatToCanonical(request.getPayload(), appliedTransformations);
            } else if ("canonical".equals(sourceFormat) && "enriched".equals(targetFormat)) {
                transformed = transformCanonicalToEnriched(request.getPayload(), appliedTransformations);
            } else {
                // Pass-through with metadata
                transformed = request.getPayload();
                appliedTransformations.add("pass-through (no mapping defined for " + sourceFormat + "→" + targetFormat + ")");
            }

            return TransformResponse.builder()
                    .sourceFormat(request.getSourceFormat())
                    .targetFormat(request.getTargetFormat())
                    .transformedPayload(transformed)
                    .appliedTransformations(appliedTransformations)
                    .transformedAt(Instant.now())
                    .success(true)
                    .message("Transformation completed successfully")
                    .build();

        } catch (Exception e) {
            log.error("Transformation failed: {}", e.getMessage(), e);
            return TransformResponse.builder()
                    .sourceFormat(request.getSourceFormat())
                    .targetFormat(request.getTargetFormat())
                    .transformedPayload(request.getPayload())
                    .appliedTransformations(appliedTransformations)
                    .transformedAt(Instant.now())
                    .success(false)
                    .message("Transformation failed: " + e.getMessage())
                    .build();
        }
    }

    // --- Private Helpers ---

    private Order findOrderOrThrow(String orderId) {
        Order order = orderStore.get(orderId);
        if (order == null) {
            throw new OrderNotFoundException(orderId);
        }
        return order;
    }

    /**
     * Enriches order items with data from inventory service response.
     * Like a webMethods map step that joins two document lists by key.
     */
    private List<OrderItem> enrichOrderItems(List<OrderItem> items,
                                              InventoryCheckResponse inventoryCheck) {
        Map<String, InventoryCheckResponse.ItemAvailability> availabilityMap = inventoryCheck
                .getItems().stream()
                .collect(Collectors.toMap(
                        InventoryCheckResponse.ItemAvailability::getProductId,
                        item -> item
                ));

        return items.stream()
                .map(item -> {
                    InventoryCheckResponse.ItemAvailability avail =
                            availabilityMap.get(item.getProductId());
                    if (avail != null) {
                        item.setProductName(avail.getProductName());
                        item.setUnitPrice(avail.getUnitPrice());
                        item.calculateLineTotal();
                    }
                    return item;
                })
                .collect(Collectors.toList());
    }

    private JsonNode transformLegacyToCanonical(JsonNode input, List<String> log) {
        ObjectNode output = objectMapper.createObjectNode();

        // Field renaming: legacy uses old field names, canonical uses standard names
        if (input.has("cust_id")) {
            output.put("customerId", input.get("cust_id").asText());
            log.add("Renamed: cust_id → customerId");
        }
        if (input.has("ord_date")) {
            output.put("orderDate", input.get("ord_date").asText());
            log.add("Renamed: ord_date → orderDate");
        }
        if (input.has("prod_list")) {
            output.set("lineItems", input.get("prod_list"));
            log.add("Renamed: prod_list → lineItems");
        }
        if (input.has("ship_to")) {
            output.put("shippingAddress", input.get("ship_to").asText());
            log.add("Renamed: ship_to → shippingAddress");
        }
        // Add canonical metadata
        output.put("_format", "canonical");
        output.put("_version", "1.0");
        output.put("_transformedAt", Instant.now().toString());
        log.add("Added canonical metadata fields");

        return output;
    }

    private JsonNode transformFlatToCanonical(JsonNode input, List<String> log) {
        ObjectNode output = objectMapper.createObjectNode();

        // Flat format: all fields at top level, canonical: nested structure
        if (input.has("customer_id")) output.put("customerId", input.get("customer_id").asText());
        if (input.has("customer_email")) output.put("customerEmail", input.get("customer_email").asText());

        // Build nested address from flat fields
        if (input.has("street") || input.has("city") || input.has("zip")) {
            ObjectNode address = objectMapper.createObjectNode();
            if (input.has("street")) address.put("street", input.get("street").asText());
            if (input.has("city")) address.put("city", input.get("city").asText());
            if (input.has("state")) address.put("state", input.get("state").asText());
            if (input.has("zip")) address.put("postalCode", input.get("zip").asText());
            if (input.has("country")) address.put("country", input.get("country").asText());
            output.set("shippingAddress", address);
            log.add("Structured flat address fields into nested shippingAddress object");
        }

        output.put("_format", "canonical");
        output.put("_version", "1.0");
        log.add("Transformed flat format to canonical nested structure");

        return output;
    }

    private JsonNode transformCanonicalToEnriched(JsonNode input, List<String> log) {
        // Deep copy and add enrichment fields
        ObjectNode output = (ObjectNode) input.deepCopy();
        output.put("_format", "enriched");
        output.put("_enrichedAt", Instant.now().toString());
        output.put("_enrichedBy", "order-service");
        log.add("Added enrichment metadata");
        return output;
    }
}
