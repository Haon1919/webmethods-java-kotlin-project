package com.example.orderservice.exception;

import com.example.orderservice.controller.OrderController;
import com.example.orderservice.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests for GlobalExceptionHandler.
 *
 * We trigger the handler indirectly by mocking the service to throw each
 * exception type, then asserting on the HTTP response code and the structured
 * ApiError JSON body that the handler produces.
 *
 * This verifies the HTTP contract for all error scenarios in one place.
 */
@WebMvcTest(OrderController.class)
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    OrderService orderService;

    @Autowired
    ObjectMapper objectMapper;

    // ── OrderNotFoundException → 404 ─────────────────────────────────────────

    @Test
    @DisplayName("maps OrderNotFoundException to 404 with NOT_FOUND error code")
    void orderNotFoundMaps404() throws Exception {
        when(orderService.getOrder("ORD-MISSING"))
                .thenThrow(new OrderNotFoundException("ORD-MISSING"));

        mockMvc.perform(get("/api/v1/orders/ORD-MISSING"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value(containsString("ORD-MISSING")))
                .andExpect(jsonPath("$.path").value("/api/v1/orders/ORD-MISSING"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    // ── InventoryException → 409 ──────────────────────────────────────────────

    @Test
    @DisplayName("maps InventoryException to 409 with INVENTORY_CONFLICT error code")
    void inventoryExceptionMaps409() throws Exception {
        when(orderService.createOrder(any()))
                .thenThrow(new InventoryException("PROD-001", 10, 3));

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOrderJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVENTORY_CONFLICT"))
                .andExpect(jsonPath("$.message").value(containsString("PROD-001")));
    }

    @Test
    @DisplayName("maps InventoryException (message-only ctor) to 409")
    void inventoryExceptionMessageOnlyMaps409() throws Exception {
        when(orderService.createOrder(any()))
                .thenThrow(new InventoryException("Service not reachable"));

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOrderJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVENTORY_CONFLICT"));
    }

    // ── MethodArgumentNotValidException → 400 ────────────────────────────────

    @Test
    @DisplayName("maps Bean Validation failure to 400 with VALIDATION_FAILED and fieldErrors array")
    void validationFailureMaps400WithFieldErrors() throws Exception {
        String invalidBody = """
                {
                    "customerId": "",
                    "customerEmail": "bad-email",
                    "shippingAddress": "123 Main St",
                    "items": [{"productId": "PROD-001", "quantity": 1}]
                }
                """;

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        hasItems("customerId", "customerEmail")))
                .andExpect(jsonPath("$.fieldErrors[*].message").isNotEmpty());
    }

    // ── WebClientResponseException → 502 ─────────────────────────────────────

    @Test
    @DisplayName("maps WebClientResponseException to 502 with DOWNSTREAM_ERROR error code")
    void webClientExceptionMaps502() throws Exception {
        when(orderService.createOrder(any()))
                .thenThrow(WebClientResponseException.create(
                        503,
                        "Service Unavailable",
                        null,
                        null,
                        StandardCharsets.UTF_8
                ));

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOrderJson()))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.error").value("DOWNSTREAM_ERROR"));
    }

    // ── IllegalStateException → 422 ──────────────────────────────────────────

    @Test
    @DisplayName("maps IllegalStateException to 422 with BUSINESS_RULE_VIOLATION error code")
    void illegalStateMaps422() throws Exception {
        when(orderService.getOrder(any()))
                .thenThrow(new IllegalStateException("State machine violation"));

        mockMvc.perform(get("/api/v1/orders/ORD-001"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.error").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message").value("State machine violation"));
    }

    // ── Generic Exception → 500 ───────────────────────────────────────────────

    @Test
    @DisplayName("maps unexpected RuntimeException to 500 with INTERNAL_ERROR error code")
    void unexpectedExceptionMaps500() throws Exception {
        when(orderService.getOrder(any()))
                .thenThrow(new RuntimeException("Something exploded"));

        mockMvc.perform(get("/api/v1/orders/ORD-001"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("INTERNAL_ERROR"))
                // Message should be generic, not exposing internals
                .andExpect(jsonPath("$.message").value("An unexpected error occurred. Please contact support."));
    }

    // ── ApiError structure ───────────────────────────────────────────────────

    @Test
    @DisplayName("ApiError always contains timestamp field")
    void apiErrorAlwaysHasTimestamp() throws Exception {
        when(orderService.getOrder("ORD-X"))
                .thenThrow(new OrderNotFoundException("ORD-X"));

        mockMvc.perform(get("/api/v1/orders/ORD-X"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("ApiError always contains path field matching the request URI")
    void apiErrorAlwaysHasPath() throws Exception {
        when(orderService.getOrder("ORD-X"))
                .thenThrow(new OrderNotFoundException("ORD-X"));

        mockMvc.perform(get("/api/v1/orders/ORD-X"))
                .andExpect(jsonPath("$.path").value("/api/v1/orders/ORD-X"));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String validOrderJson() {
        return """
                {
                    "customerId": "CUST-001",
                    "customerEmail": "alice@example.com",
                    "shippingAddress": "123 Main St",
                    "items": [{"productId": "PROD-001", "quantity": 2}]
                }
                """;
    }
}
