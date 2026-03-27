package com.example.orderservice.controller;

import com.example.orderservice.TestFixtures;
import com.example.orderservice.dto.OrderResponse;
import com.example.orderservice.dto.TransformResponse;
import com.example.orderservice.exception.InventoryException;
import com.example.orderservice.exception.OrderNotFoundException;
import com.example.orderservice.model.OrderStatus;
import com.example.orderservice.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * MockMvc-based controller tests.
 *
 * @WebMvcTest spins up only the web layer (no full application context), which is
 * fast. The underlying service is replaced with a Mockito mock via @MockBean.
 *
 * Each nested class covers one endpoint. The pattern:
 *   - "happy path" → 2xx response, correct JSON
 *   - "validation error" → 400 with field errors
 *   - "not found" → 404 ApiError
 *   - "downstream failure" → 409/502 ApiError
 */
@WebMvcTest(OrderController.class)
@DisplayName("OrderController (MockMvc)")
class OrderControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    OrderService orderService;

    @Autowired
    ObjectMapper objectMapper;

    // ── POST /api/v1/orders ───────────────────────────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/orders")
    class CreateOrder {

        @Test
        @DisplayName("returns 201 with orderId on success")
        void returns201OnSuccess() throws Exception {
            OrderResponse resp = buildOrderResponse("ORD-ABC12345", OrderStatus.PENDING);
            when(orderService.createOrder(any())).thenReturn(resp);

            mockMvc.perform(post("/api/v1/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(TestFixtures.validOrderRequest())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.orderId").value("ORD-ABC12345"))
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.message").value("Order created successfully"));
        }

        @Test
        @DisplayName("returns 400 when customerId is blank")
        void returns400WhenCustomerIdBlank() throws Exception {
            var request = TestFixtures.validOrderRequest();
            request.setCustomerId("");

            mockMvc.perform(post("/api/v1/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("customerId")));
        }

        @Test
        @DisplayName("returns 400 when customerEmail is invalid")
        void returns400WhenEmailInvalid() throws Exception {
            var request = TestFixtures.validOrderRequest();
            request.setCustomerEmail("not-an-email");

            mockMvc.perform(post("/api/v1/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("customerEmail")));
        }

        @Test
        @DisplayName("returns 400 when items list is empty")
        void returns400WhenItemsEmpty() throws Exception {
            var request = TestFixtures.validOrderRequest();
            request.setItems(List.of());

            mockMvc.perform(post("/api/v1/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("items")));
        }

        @Test
        @DisplayName("returns 409 when inventory is insufficient")
        void returns409WhenInventoryInsufficient() throws Exception {
            when(orderService.createOrder(any()))
                    .thenThrow(new InventoryException("PROD-001", 5, 2));

            mockMvc.perform(post("/api/v1/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(TestFixtures.validOrderRequest())))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("INVENTORY_CONFLICT"));
        }
    }

    // ── GET /api/v1/orders/{orderId} ──────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/orders/{orderId}")
    class GetOrder {

        @Test
        @DisplayName("returns 200 with order data when order exists")
        void returns200WithOrderData() throws Exception {
            OrderResponse resp = buildOrderResponse("ORD-ABC12345", OrderStatus.PENDING);
            when(orderService.getOrder("ORD-ABC12345")).thenReturn(resp);

            mockMvc.perform(get("/api/v1/orders/ORD-ABC12345"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.orderId").value("ORD-ABC12345"))
                    .andExpect(jsonPath("$.customerId").value("CUST-001"));
        }

        @Test
        @DisplayName("returns 404 ApiError when order does not exist")
        void returns404WhenOrderNotFound() throws Exception {
            when(orderService.getOrder("ORD-GHOST"))
                    .thenThrow(new OrderNotFoundException("ORD-GHOST"));

            mockMvc.perform(get("/api/v1/orders/ORD-GHOST"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                    .andExpect(jsonPath("$.message").value(containsString("ORD-GHOST")));
        }
    }

    // ── GET /api/v1/orders ────────────────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/orders")
    class ListOrders {

        @Test
        @DisplayName("returns 200 with list of orders")
        void returns200WithOrders() throws Exception {
            List<OrderResponse> orders = List.of(
                    buildOrderResponse("ORD-001", OrderStatus.PENDING),
                    buildOrderResponse("ORD-002", OrderStatus.CONFIRMED)
            );
            when(orderService.listOrders(null)).thenReturn(orders);

            mockMvc.perform(get("/api/v1/orders"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].orderId").value("ORD-001"));
        }

        @Test
        @DisplayName("passes customerId filter to service when provided as query param")
        void passesCustomerIdFilterToService() throws Exception {
            when(orderService.listOrders("CUST-001")).thenReturn(List.of());

            mockMvc.perform(get("/api/v1/orders").param("customerId", "CUST-001"))
                    .andExpect(status().isOk());

            verify(orderService).listOrders("CUST-001");
        }
    }

    // ── PUT /api/v1/orders/{orderId}/status ───────────────────────────────────

    @Nested
    @DisplayName("PUT /api/v1/orders/{orderId}/status")
    class UpdateStatus {

        @Test
        @DisplayName("returns 200 with updated order on valid transition")
        void returns200OnValidTransition() throws Exception {
            OrderResponse resp = buildOrderResponse("ORD-ABC12345", OrderStatus.CONFIRMED);
            when(orderService.updateOrderStatus(eq("ORD-ABC12345"), any())).thenReturn(resp);

            mockMvc.perform(put("/api/v1/orders/ORD-ABC12345/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    TestFixtures.statusUpdate(OrderStatus.CONFIRMED))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CONFIRMED"));
        }

        @Test
        @DisplayName("returns 422 on invalid status transition")
        void returns422OnInvalidTransition() throws Exception {
            when(orderService.updateOrderStatus(eq("ORD-ABC12345"), any()))
                    .thenThrow(new IllegalStateException("Cannot transition from PENDING to SHIPPED"));

            mockMvc.perform(put("/api/v1/orders/ORD-ABC12345/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    TestFixtures.statusUpdate(OrderStatus.SHIPPED))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.error").value("BUSINESS_RULE_VIOLATION"));
        }

        @Test
        @DisplayName("returns 400 when status field is missing in request body")
        void returns400WhenStatusMissing() throws Exception {
            mockMvc.perform(put("/api/v1/orders/ORD-ABC12345/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\": \"no status here\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("returns 404 when order does not exist")
        void returns404WhenOrderNotFound() throws Exception {
            when(orderService.updateOrderStatus(eq("ORD-GHOST"), any()))
                    .thenThrow(new OrderNotFoundException("ORD-GHOST"));

            mockMvc.perform(put("/api/v1/orders/ORD-GHOST/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    TestFixtures.statusUpdate(OrderStatus.CONFIRMED))))
                    .andExpect(status().isNotFound());
        }
    }

    // ── POST /api/v1/orders/transform ─────────────────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/orders/transform")
    class TransformDocument {

        @Test
        @DisplayName("returns 200 with transformed payload")
        void returns200WithTransformedPayload() throws Exception {
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("customerId", "CUST-001");

            TransformResponse resp = TransformResponse.builder()
                    .sourceFormat("legacy")
                    .targetFormat("canonical")
                    .transformedPayload(payload)
                    .appliedTransformations(List.of("Renamed: cust_id → customerId"))
                    .transformedAt(Instant.now())
                    .success(true)
                    .message("Transformation completed successfully")
                    .build();

            when(orderService.transformDocument(any())).thenReturn(resp);

            mockMvc.perform(post("/api/v1/orders/transform")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    TestFixtures.legacyToCanonicalRequest())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.sourceFormat").value("legacy"))
                    .andExpect(jsonPath("$.appliedTransformations", hasSize(1)));
        }

        @Test
        @DisplayName("returns 400 when sourceFormat is missing")
        void returns400WhenSourceFormatMissing() throws Exception {
            String body = objectMapper.writeValueAsString(TestFixtures.legacyToCanonicalRequest())
                    .replace("\"legacy\"", "\"\"");

            mockMvc.perform(post("/api/v1/orders/transform")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
        }
    }

    // ── GET /api/v1/orders/health ─────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/orders/health returns 200 UP")
    void healthReturns200() throws Exception {
        mockMvc.perform(get("/api/v1/orders/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("order-service"));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private OrderResponse buildOrderResponse(String orderId, OrderStatus status) {
        return OrderResponse.builder()
                .orderId(orderId)
                .customerId("CUST-001")
                .customerEmail("alice@example.com")
                .status(status)
                .totalAmount(new BigDecimal("299.98"))
                .currency("USD")
                .shippingAddress("123 Main St")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .message("Order created successfully")
                .build();
    }
}
