package com.example.orderservice.service;

import com.example.orderservice.TestFixtures;
import com.example.orderservice.dto.InventoryCheckResponse;
import com.example.orderservice.dto.OrderRequest;
import com.example.orderservice.dto.OrderResponse;
import com.example.orderservice.dto.StatusUpdateRequest;
import com.example.orderservice.dto.TransformRequest;
import com.example.orderservice.dto.TransformResponse;
import com.example.orderservice.exception.InventoryException;
import com.example.orderservice.exception.OrderNotFoundException;
import com.example.orderservice.model.Order;
import com.example.orderservice.model.OrderStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Unit tests for OrderService.
 *
 * Uses Mockito to isolate the service from its collaborators (InventoryClient).
 * AssertJ fluent assertions provide readable, expressive test assertions.
 *
 * Pattern: Arrange → Act → Assert (AAA) throughout.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService")
class OrderServiceTest {

    @Mock
    private InventoryClient inventoryClient;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(inventoryClient, new ObjectMapper());
    }

    // ── Order Creation ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("createOrder")
    class CreateOrder {

        @Test
        @DisplayName("creates order successfully when all items are available")
        void createsOrderWhenInventoryAvailable() {
            // Arrange
            OrderRequest request = TestFixtures.validOrderRequest();
            InventoryCheckResponse inventoryResponse =
                    TestFixtures.allAvailableResponse(List.of("PROD-001"));
            when(inventoryClient.checkInventory(anyList())).thenReturn(inventoryResponse);

            // Act
            OrderResponse response = orderService.createOrder(request);

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getOrderId()).startsWith("ORD-");
            assertThat(response.getCustomerId()).isEqualTo("CUST-001");
            assertThat(response.getCustomerEmail()).isEqualTo("alice@example.com");
            assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
            assertThat(response.getMessage()).isEqualTo("Order created successfully");
        }

        @Test
        @DisplayName("enriches order items with product name and price from inventory")
        void enrichesItemsWithInventoryData() {
            // Arrange
            OrderRequest request = TestFixtures.validOrderRequest();
            InventoryCheckResponse inventoryResponse =
                    TestFixtures.allAvailableResponse(List.of("PROD-001"));
            when(inventoryClient.checkInventory(anyList())).thenReturn(inventoryResponse);

            // Act
            OrderResponse response = orderService.createOrder(request);

            // Assert – items should be enriched with name and price
            assertThat(response.getItems()).hasSize(1);
            assertThat(response.getItems().get(0).getProductName()).isEqualTo("Product PROD-001");
            assertThat(response.getItems().get(0).getUnitPrice())
                    .isEqualByComparingTo(new BigDecimal("149.99"));
        }

        @Test
        @DisplayName("calculates total amount correctly from enriched items")
        void calculatesTotalAmountFromEnrichedItems() {
            // Arrange – 2 units of PROD-001 at 149.99 = 299.98
            OrderRequest request = TestFixtures.validOrderRequest(); // qty = 2
            InventoryCheckResponse inventoryResponse =
                    TestFixtures.allAvailableResponse(List.of("PROD-001"));
            when(inventoryClient.checkInventory(anyList())).thenReturn(inventoryResponse);

            // Act
            OrderResponse response = orderService.createOrder(request);

            // Assert
            assertThat(response.getTotalAmount())
                    .isEqualByComparingTo(new BigDecimal("299.98"));
        }

        @Test
        @DisplayName("throws InventoryException when item is unavailable")
        void throwsInventoryExceptionWhenItemUnavailable() {
            // Arrange
            OrderRequest request = TestFixtures.validOrderRequest();
            InventoryCheckResponse unavailable =
                    TestFixtures.unavailableResponse("PROD-001", 5, 2);
            when(inventoryClient.checkInventory(anyList())).thenReturn(unavailable);

            // Act + Assert
            assertThatThrownBy(() -> orderService.createOrder(request))
                    .isInstanceOf(InventoryException.class)
                    .hasMessageContaining("PROD-001")
                    .hasMessageContaining("requested 5")
                    .hasMessageContaining("available 2");
        }

        @Test
        @DisplayName("propagates InventoryException thrown by InventoryClient")
        void propagatesInventoryClientException() {
            // Arrange
            OrderRequest request = TestFixtures.validOrderRequest();
            when(inventoryClient.checkInventory(anyList()))
                    .thenThrow(new InventoryException("Service unreachable"));

            // Act + Assert
            assertThatThrownBy(() -> orderService.createOrder(request))
                    .isInstanceOf(InventoryException.class)
                    .hasMessageContaining("Service unreachable");
        }

        @Test
        @DisplayName("stores notes on order when provided")
        void storesNotesWhenProvided() {
            // Arrange
            OrderRequest request = TestFixtures.validOrderRequest();
            request.setNotes("Handle with care");
            when(inventoryClient.checkInventory(anyList()))
                    .thenReturn(TestFixtures.allAvailableResponse(List.of("PROD-001")));

            // Act
            OrderResponse response = orderService.createOrder(request);

            // Assert
            assertThat(response.getNotes()).isEqualTo("Handle with care");
        }

        @Test
        @DisplayName("defaults currency to USD when not specified")
        void defaultsCurrencyToUSD() {
            // Arrange
            OrderRequest request = TestFixtures.validOrderRequest();
            request.setCurrency(null);
            when(inventoryClient.checkInventory(anyList()))
                    .thenReturn(TestFixtures.allAvailableResponse(List.of("PROD-001")));

            // Act
            OrderResponse response = orderService.createOrder(request);

            // Assert
            assertThat(response.getCurrency()).isEqualTo("USD");
        }
    }

    // ── Order Retrieval ───────────────────────────────────────────────────────

    @Nested
    @DisplayName("getOrder")
    class GetOrder {

        @Test
        @DisplayName("returns order when it exists")
        void returnsOrderWhenExists() {
            // Arrange – create an order first
            OrderRequest request = TestFixtures.validOrderRequest();
            when(inventoryClient.checkInventory(anyList()))
                    .thenReturn(TestFixtures.allAvailableResponse(List.of("PROD-001")));
            OrderResponse created = orderService.createOrder(request);

            // Act
            OrderResponse fetched = orderService.getOrder(created.getOrderId());

            // Assert
            assertThat(fetched.getOrderId()).isEqualTo(created.getOrderId());
            assertThat(fetched.getCustomerId()).isEqualTo("CUST-001");
        }

        @Test
        @DisplayName("throws OrderNotFoundException when order does not exist")
        void throwsNotFoundForMissingOrder() {
            assertThatThrownBy(() -> orderService.getOrder("ORD-DOESNOTEXIST"))
                    .isInstanceOf(OrderNotFoundException.class)
                    .hasMessageContaining("ORD-DOESNOTEXIST");
        }
    }

    // ── List Orders ───────────────────────────────────────────────────────────

    @Nested
    @DisplayName("listOrders")
    class ListOrders {

        @Test
        @DisplayName("returns all orders when no customer filter applied")
        void returnsAllOrdersWithoutFilter() {
            // Arrange – create two orders for different customers
            OrderRequest req1 = TestFixtures.validOrderRequest();
            req1.setCustomerId("CUST-001");
            OrderRequest req2 = TestFixtures.validOrderRequest();
            req2.setCustomerId("CUST-002");

            when(inventoryClient.checkInventory(anyList()))
                    .thenReturn(TestFixtures.allAvailableResponse(List.of("PROD-001")));
            orderService.createOrder(req1);
            orderService.createOrder(req2);

            // Act
            List<OrderResponse> orders = orderService.listOrders(null);

            // Assert
            assertThat(orders).hasSize(2);
        }

        @Test
        @DisplayName("filters orders by customer ID when filter is provided")
        void filtersOrdersByCustomerId() {
            // Arrange
            OrderRequest req1 = TestFixtures.validOrderRequest();
            req1.setCustomerId("CUST-001");
            OrderRequest req2 = TestFixtures.validOrderRequest();
            req2.setCustomerId("CUST-002");

            when(inventoryClient.checkInventory(anyList()))
                    .thenReturn(TestFixtures.allAvailableResponse(List.of("PROD-001")));
            orderService.createOrder(req1);
            orderService.createOrder(req2);

            // Act
            List<OrderResponse> orders = orderService.listOrders("CUST-001");

            // Assert
            assertThat(orders).hasSize(1);
            assertThat(orders.get(0).getCustomerId()).isEqualTo("CUST-001");
        }

        @Test
        @DisplayName("returns empty list when no orders exist")
        void returnsEmptyListWhenNoOrders() {
            List<OrderResponse> orders = orderService.listOrders(null);
            assertThat(orders).isEmpty();
        }
    }

    // ── Status Transitions ────────────────────────────────────────────────────

    @Nested
    @DisplayName("updateOrderStatus")
    class UpdateOrderStatus {

        private String createdOrderId;

        @BeforeEach
        void createOrder() {
            when(inventoryClient.checkInventory(anyList()))
                    .thenReturn(TestFixtures.allAvailableResponse(List.of("PROD-001")));
            createdOrderId = orderService.createOrder(TestFixtures.validOrderRequest()).getOrderId();
        }

        @Test
        @DisplayName("transitions PENDING → CONFIRMED successfully")
        void pendingToConfirmed() {
            OrderResponse response = orderService.updateOrderStatus(
                    createdOrderId, TestFixtures.statusUpdate(OrderStatus.CONFIRMED));
            assertThat(response.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        }

        @Test
        @DisplayName("transitions PENDING → CANCELLED successfully")
        void pendingToCancelled() {
            OrderResponse response = orderService.updateOrderStatus(
                    createdOrderId, TestFixtures.statusUpdate(OrderStatus.CANCELLED));
            assertThat(response.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        }

        @Test
        @DisplayName("appends reason to order notes during status update")
        void appendsReasonToNotes() {
            OrderResponse response = orderService.updateOrderStatus(
                    createdOrderId, TestFixtures.statusUpdate(OrderStatus.CONFIRMED, "Inventory confirmed"));
            assertThat(response.getNotes()).contains("Inventory confirmed");
        }

        @Test
        @DisplayName("throws IllegalStateException for invalid PENDING → SHIPPED transition")
        void rejectsInvalidTransitionPendingToShipped() {
            assertThatThrownBy(() -> orderService.updateOrderStatus(
                    createdOrderId, TestFixtures.statusUpdate(OrderStatus.SHIPPED)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("PENDING")
                    .hasMessageContaining("SHIPPED");
        }

        @Test
        @DisplayName("throws IllegalStateException for invalid DELIVERED → CANCELLED transition")
        void rejectsTransitionFromDelivered() {
            // Walk the order through to DELIVERED
            orderService.updateOrderStatus(createdOrderId, TestFixtures.statusUpdate(OrderStatus.CONFIRMED));
            orderService.updateOrderStatus(createdOrderId, TestFixtures.statusUpdate(OrderStatus.PROCESSING));
            orderService.updateOrderStatus(createdOrderId, TestFixtures.statusUpdate(OrderStatus.SHIPPED));
            orderService.updateOrderStatus(createdOrderId, TestFixtures.statusUpdate(OrderStatus.DELIVERED));

            // Now try to cancel — should fail
            assertThatThrownBy(() -> orderService.updateOrderStatus(
                    createdOrderId, TestFixtures.statusUpdate(OrderStatus.CANCELLED)))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("throws OrderNotFoundException for unknown orderId")
        void throwsNotFoundForUnknownOrder() {
            assertThatThrownBy(() -> orderService.updateOrderStatus(
                    "ORD-GHOST", TestFixtures.statusUpdate(OrderStatus.CONFIRMED)))
                    .isInstanceOf(OrderNotFoundException.class);
        }
    }

    // ── Document Transformation ───────────────────────────────────────────────

    @Nested
    @DisplayName("transformDocument")
    class TransformDocument {

        @Test
        @DisplayName("transforms legacy format to canonical — renames fields and adds metadata")
        void transformsLegacyToCanonical() {
            TransformRequest request = TestFixtures.legacyToCanonicalRequest();

            TransformResponse response = orderService.transformDocument(request);

            assertThat(response.isSuccess()).isTrue();
            assertThat(response.getSourceFormat()).isEqualTo("legacy");
            assertThat(response.getTargetFormat()).isEqualTo("canonical");
            assertThat(response.getTransformedPayload().has("customerId")).isTrue();
            assertThat(response.getTransformedPayload().get("customerId").asText()).isEqualTo("CUST-001");
            assertThat(response.getTransformedPayload().has("_format")).isTrue();
            assertThat(response.getAppliedTransformations()).isNotEmpty();
        }

        @Test
        @DisplayName("transforms flat format to canonical — nests address fields")
        void transformsFlatToCanonical() {
            TransformRequest request = TestFixtures.flatToCanonicalRequest();

            TransformResponse response = orderService.transformDocument(request);

            assertThat(response.isSuccess()).isTrue();
            assertThat(response.getTransformedPayload().has("shippingAddress")).isTrue();
            assertThat(response.getTransformedPayload().get("shippingAddress").get("city").asText())
                    .isEqualTo("Springfield");
        }

        @Test
        @DisplayName("transforms canonical format to enriched — adds enrichment metadata")
        void transformsCanonicalToEnriched() {
            TransformRequest request = TestFixtures.canonicalToEnrichedRequest();

            TransformResponse response = orderService.transformDocument(request);

            assertThat(response.isSuccess()).isTrue();
            assertThat(response.getTransformedPayload().get("_format").asText()).isEqualTo("enriched");
            assertThat(response.getTransformedPayload().has("_enrichedBy")).isTrue();
        }

        @Test
        @DisplayName("uses pass-through for unknown format pairs")
        void passThroughForUnknownFormats() {
            TransformRequest request = TestFixtures.unknownFormatRequest();

            TransformResponse response = orderService.transformDocument(request);

            assertThat(response.isSuccess()).isTrue();
            assertThat(response.getAppliedTransformations().get(0)).contains("pass-through");
        }

        @Test
        @DisplayName("records applied transformations in response")
        void recordsAppliedTransformations() {
            TransformRequest request = TestFixtures.legacyToCanonicalRequest();

            TransformResponse response = orderService.transformDocument(request);

            assertThat(response.getAppliedTransformations())
                    .anyMatch(t -> t.contains("cust_id"))
                    .anyMatch(t -> t.contains("customerId"));
        }
    }
}
