package com.example.inventoryservice.controller

import com.example.inventoryservice.TestFixtures
import com.example.inventoryservice.model.*
import com.example.inventoryservice.service.InventoryService
import com.fasterxml.jackson.databind.ObjectMapper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.hamcrest.Matchers.*
import java.math.BigDecimal
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever

/**
 * MockMvc tests for InventoryController.
 *
 * Uses Spring's @WebMvcTest + Mockito (via @MockBean + mockito-kotlin)
 * rather than MockK for the controller layer, because Spring Boot's test
 * infrastructure uses Mockito's proxy-based mocking internally.
 *
 * For pure unit tests of the service layer we use MockK (see InventoryServiceTest).
 * This is a common pattern in mixed Kotlin/Spring projects.
 */
@WebMvcTest(InventoryController::class)
@DisplayName("InventoryController (MockMvc)")
class InventoryControllerTest {

    @Autowired
    lateinit var mockMvc: MockMvc

    @MockBean
    lateinit var inventoryService: InventoryService

    @Autowired
    lateinit var objectMapper: ObjectMapper

    // ── POST /inventory/validate ──────────────────────────────────────────────

    @Nested
    @DisplayName("POST /inventory/validate")
    inner class ValidateInventory {

        @Test
        @DisplayName("returns 200 with allAvailable=true when all items in stock")
        fun returns200WhenAllAvailable() {
            val responseObj = InventoryCheckResponse(
                allAvailable = true,
                items = listOf(TestFixtures.availableItem()),
                message = "All items available"
            )
            whenever(inventoryService.validateInventory(any())).thenReturn(responseObj)

            mockMvc.perform(
                post("/inventory/validate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validationRequestJson("PROD-001", 1))
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.allAvailable").value(true))
                .andExpect(jsonPath("$.items", hasSize<Any>(1)))
                .andExpect(jsonPath("$.items[0].available").value(true))
        }

        @Test
        @DisplayName("returns 200 with allAvailable=false when a product is out of stock")
        fun returns200WhenItemUnavailable() {
            val responseObj = InventoryCheckResponse(
                allAvailable = false,
                items = listOf(TestFixtures.unavailableItem()),
                message = "Insufficient stock"
            )
            whenever(inventoryService.validateInventory(any())).thenReturn(responseObj)

            mockMvc.perform(
                post("/inventory/validate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validationRequestJson("PROD-004", 1))
            )
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.allAvailable").value(false))
                .andExpect(jsonPath("$.items[0].available").value(false))
        }

        @Test
        @DisplayName("includes product name and unit price in each item availability")
        fun includesProductDetailsInResponse() {
            val item = ItemAvailability(
                productId = "PROD-001",
                productName = "Industrial Sensor Module",
                requestedQuantity = 2,
                availableQuantity = 250,
                available = true,
                unitPrice = BigDecimal("149.99")
            )
            val responseObj = InventoryCheckResponse(true, listOf(item))
            whenever(inventoryService.validateInventory(any())).thenReturn(responseObj)

            mockMvc.perform(
                post("/inventory/validate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validationRequestJson("PROD-001", 2))
            )
                .andExpect(jsonPath("$.items[0].productName").value("Industrial Sensor Module"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(149.99))
        }
    }

    // ── GET /inventory/{productId} ────────────────────────────────────────────

    @Nested
    @DisplayName("GET /inventory/{productId}")
    inner class GetProduct {

        @Test
        @DisplayName("returns 200 with product availability when product exists")
        fun returns200WhenProductExists() {
            val item = TestFixtures.availableItem(productId = "PROD-001", availableQty = 250)
            whenever(inventoryService.getProduct("PROD-001")).thenReturn(item)

            mockMvc.perform(get("/inventory/PROD-001"))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.productId").value("PROD-001"))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.availableQuantity").value(250))
        }

        @Test
        @DisplayName("returns 404 when product does not exist")
        fun returns404WhenProductNotFound() {
            whenever(inventoryService.getProduct("PROD-UNKNOWN")).thenReturn(null)

            mockMvc.perform(get("/inventory/PROD-UNKNOWN"))
                .andExpect(status().isNotFound)
        }
    }

    // ── GET /inventory ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("GET /inventory")
    inner class ListProducts {

        @Test
        @DisplayName("returns 200 with all active products")
        fun returns200WithAllProducts() {
            val products = listOf(
                TestFixtures.product(productId = "PROD-001"),
                TestFixtures.product(productId = "PROD-002")
            )
            whenever(inventoryService.listProducts(null)).thenReturn(products)

            mockMvc.perform(get("/inventory"))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$", hasSize<Any>(2)))
                .andExpect(jsonPath("$[0].productId").value("PROD-001"))
        }

        @Test
        @DisplayName("passes category filter to service when provided as query param")
        fun passesCategoryFilterToService() {
            whenever(inventoryService.listProducts("electronics"))
                .thenReturn(listOf(TestFixtures.product()))

            mockMvc.perform(get("/inventory").param("category", "electronics"))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$[0].category").value("electronics"))

            verify(inventoryService).listProducts("electronics")
        }

        @Test
        @DisplayName("returns empty array for category with no products")
        fun returnsEmptyArrayForUnknownCategory() {
            whenever(inventoryService.listProducts("NONEXISTENT")).thenReturn(emptyList())

            mockMvc.perform(get("/inventory").param("category", "NONEXISTENT"))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$", hasSize<Any>(0)))
        }
    }

    // ── GET /inventory/alerts/low-stock ───────────────────────────────────────

    @Nested
    @DisplayName("GET /inventory/alerts/low-stock")
    inner class LowStockAlerts {

        @Test
        @DisplayName("returns 200 with list of low-stock alert maps")
        fun returns200WithAlerts() {
            val alerts = listOf(
                mapOf<String, Any>(
                    "severity" to "CRITICAL",
                    "productId" to "PROD-004",
                    "name" to "Secure Vault Module",
                    "stockQuantity" to 0,
                    "message" to "OUT OF STOCK"
                ),
                mapOf<String, Any>(
                    "severity" to "WARNING",
                    "productId" to "PROD-003",
                    "name" to "Data Integration Adapter",
                    "stockQuantity" to 8,
                    "threshold" to 10,
                    "message" to "Low stock — only 8 remaining"
                )
            )
            whenever(inventoryService.getLowStockAlerts()).thenReturn(alerts)

            mockMvc.perform(get("/inventory/alerts/low-stock"))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$", hasSize<Any>(2)))
                .andExpect(jsonPath("$[0].severity").value("CRITICAL"))
                .andExpect(jsonPath("$[1].severity").value("WARNING"))
        }

        @Test
        @DisplayName("returns empty array when all products are well stocked")
        fun returnsEmptyWhenNoAlerts() {
            whenever(inventoryService.getLowStockAlerts()).thenReturn(emptyList())

            mockMvc.perform(get("/inventory/alerts/low-stock"))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$", hasSize<Any>(0)))
        }
    }

    // ── GET /inventory/health ─────────────────────────────────────────────────

    @Test
    @DisplayName("GET /inventory/health returns 200 UP")
    fun healthReturns200() {
        mockMvc.perform(get("/inventory/health"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("inventory-service"))
            .andExpect(jsonPath("$.language").value("Kotlin"))
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun validationRequestJson(productId: String, quantity: Int): String =
        """{"items": [{"productId": "$productId", "quantity": $quantity}]}"""
}
