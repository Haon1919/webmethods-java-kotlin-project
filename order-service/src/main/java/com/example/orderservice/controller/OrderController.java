package com.example.orderservice.controller;

import com.example.orderservice.dto.OrderRequest;
import com.example.orderservice.dto.OrderResponse;
import com.example.orderservice.dto.StatusUpdateRequest;
import com.example.orderservice.dto.TransformRequest;
import com.example.orderservice.dto.TransformResponse;
import com.example.orderservice.service.OrderService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST Controller — the HTTP layer for the Order Service.
 *
 * In webMethods terms, this is equivalent to:
 *   - A REST API descriptor that maps URLs to services
 *   - Or an IS listener that routes HTTP requests to flow services
 *
 * @RestController = @Controller + @ResponseBody (auto-serializes return values to JSON)
 * @RequestMapping sets the base URL path for all methods in this controller
 *
 * Key annotations:
 *   @GetMapping    → HTTP GET  (retrieve)
 *   @PostMapping   → HTTP POST (create)
 *   @PutMapping    → HTTP PUT  (update)
 *   @DeleteMapping → HTTP DELETE
 *   @PathVariable  → URL path segment (like {orderId})
 *   @RequestBody   → Deserializes JSON body to Java object
 *   @RequestParam  → Query string parameter (?customerId=...)
 *   @Valid         → Triggers Bean Validation on the request body
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * POST /api/v1/orders
     * Create a new order. Validates inventory before confirming.
     *
     * webMethods equivalent: pub.flow:invokeService on a createOrder service
     *   triggered by REST resource descriptor POST /orders
     */
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody OrderRequest request) {
        log.info("POST /api/v1/orders - customer: {}", request.getCustomerId());
        OrderResponse response = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * GET /api/v1/orders/{orderId}
     * Retrieve a specific order by ID.
     */
    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(@PathVariable String orderId) {
        log.debug("GET /api/v1/orders/{}", orderId);
        OrderResponse response = orderService.getOrder(orderId);
        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/v1/orders?customerId=CUST-001
     * List all orders, optionally filtered by customer.
     */
    @GetMapping
    public ResponseEntity<List<OrderResponse>> listOrders(
            @RequestParam(required = false) String customerId) {
        log.debug("GET /api/v1/orders - filter by customer: {}", customerId);
        List<OrderResponse> orders = orderService.listOrders(customerId);
        return ResponseEntity.ok(orders);
    }

    /**
     * PUT /api/v1/orders/{orderId}/status
     * Update order status (with business rule validation for state transitions).
     */
    @PutMapping("/{orderId}/status")
    public ResponseEntity<OrderResponse> updateStatus(
            @PathVariable String orderId,
            @Valid @RequestBody StatusUpdateRequest request) {
        log.info("PUT /api/v1/orders/{}/status → {}", orderId, request.getStatus());
        OrderResponse response = orderService.updateOrderStatus(orderId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/v1/orders/transform
     * Document transformation endpoint — like webMethods' document mapping services.
     * Accepts a JSON payload and transforms it from one format to another.
     *
     * Example use case: converting a legacy ERP order format to your canonical model.
     */
    @PostMapping("/transform")
    public ResponseEntity<TransformResponse> transformDocument(
            @Valid @RequestBody TransformRequest request) {
        log.info("POST /api/v1/orders/transform - {} → {}",
                request.getSourceFormat(), request.getTargetFormat());
        TransformResponse response = orderService.transformDocument(request);
        return ResponseEntity.ok(response);
    }

    /**
     * GET /api/v1/orders/health
     * Simple health endpoint for downstream consumers.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "order-service",
                "version", "1.0.0"
        ));
    }
}
