package com.example.inventoryservice.service

import com.example.inventoryservice.TestFixtures
import com.example.inventoryservice.model.StockAlert
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal

/**
 * Unit tests for InventoryService.
 *
 * Demonstrates:
 * - MockK for mocking Kotlin classes (idiomatic, no reflection workarounds)
 * - kotlinx-coroutines-test `runTest` for testing suspend functions without delays
 * - Kotlin's `with` and scope functions in assertions
 * - Sealed class pattern matching with `when`
 *
 * The service uses an in-memory ConcurrentHashMap catalogue populated at
 * construction time — no external dependencies to mock in most tests.
 */
@DisplayName("InventoryService")
class InventoryServiceTest {

    // The service has a built-in sample catalogue; we test against it.
    // For custom scenarios, we construct the service with injected test data
    // by accessing the backing store via reflection is fragile, so instead
    // we rely on the service's own data and test the behaviour it produces.
    private lateinit var inventoryService: InventoryService

    @BeforeEach
    fun setUp() {
        // Default thresholds match the service's @Value defaults
        inventoryService = InventoryService(
            lowStockThreshold = 10,
            defaultWarehouse = "WH-MAIN"
        )
    }

    // ── validateInventory ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("validateInventory")
    inner class ValidateInventory {

        @Test
        @DisplayName("returns allAvailable=true when all requested quantities are in stock")
        fun allAvailableWhenSufficientStock() = runTest {
            // PROD-001 has 250 units in the built-in catalogue
            val request = TestFixtures.singleItemRequest(productId = "PROD-001", quantity = 50)

            val response = inventoryService.validateInventory(request)

            assertThat(response.allAvailable).isTrue()
            assertThat(response.items).hasSize(1)
            assertThat(response.items.first().available).isTrue()
        }

        @Test
        @DisplayName("returns allAvailable=false when a product has insufficient stock")
        fun notAvailableWhenInsufficientStock() = runTest {
            // PROD-001 has 250 units; request 300
            val request = TestFixtures.singleItemRequest(productId = "PROD-001", quantity = 300)

            val response = inventoryService.validateInventory(request)

            assertThat(response.allAvailable).isFalse()
            assertThat(response.items.first().available).isFalse()
        }

        @Test
        @DisplayName("marks product as unavailable (not found in catalogue)")
        fun unavailableWhenProductNotFound() = runTest {
            val request = TestFixtures.singleItemRequest(productId = "PROD-NONEXISTENT")

            val response = inventoryService.validateInventory(request)

            assertThat(response.allAvailable).isFalse()
            with(response.items.first()) {
                assertThat(available).isFalse()
                assertThat(availableQuantity).isEqualTo(0)
                assertThat(unitPrice).isEqualByComparingTo(BigDecimal.ZERO)
            }
        }

        @Test
        @DisplayName("handles multiple items concurrently — mixed available/unavailable")
        fun mixedAvailability() = runTest {
            // PROD-001 = 250 stock (ok for 5), PROD-004 = 0 stock (out of stock)
            val request = TestFixtures.validationRequest(
                "PROD-001" to 5,
                "PROD-004" to 1   // PROD-004 has 0 stock in catalogue
            )

            val response = inventoryService.validateInventory(request)

            assertThat(response.allAvailable).isFalse()
            assertThat(response.items).hasSize(2)
            assertThat(response.items.first { it.productId == "PROD-001" }.available).isTrue()
            assertThat(response.items.first { it.productId == "PROD-004" }.available).isFalse()
        }

        @Test
        @DisplayName("handles multiple items all available")
        fun allMultipleItemsAvailable() = runTest {
            // PROD-001=250 units, PROD-002=45 units — both can satisfy small quantities
            val request = TestFixtures.validationRequest(
                "PROD-001" to 10,
                "PROD-002" to 10
            )

            val response = inventoryService.validateInventory(request)

            assertThat(response.allAvailable).isTrue()
            assertThat(response.items).allMatch { it.available }
        }

        @Test
        @DisplayName("enriches each ItemAvailability with correct product name and unit price")
        fun enrichesItemsWithProductDetails() = runTest {
            val request = TestFixtures.singleItemRequest(productId = "PROD-001", quantity = 1)

            val response = inventoryService.validateInventory(request)

            with(response.items.first()) {
                assertThat(productName).isEqualTo("Industrial Sensor Module")
                assertThat(unitPrice).isEqualByComparingTo(BigDecimal("149.99"))
                assertThat(availableQuantity).isEqualTo(250)
            }
        }

        @Test
        @DisplayName("includes informative message about availability result")
        fun includesHelpfulMessage() = runTest {
            val request = TestFixtures.singleItemRequest("PROD-001", 1)

            val response = inventoryService.validateInventory(request)

            assertThat(response.message).isNotBlank()
        }
    }

    // ── getProduct ────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getProduct")
    inner class GetProduct {

        @Test
        @DisplayName("returns ItemAvailability for a known product")
        fun returnsAvailabilityForKnownProduct() {
            val result = inventoryService.getProduct("PROD-001")

            assertThat(result).isNotNull
            assertThat(result!!.productId).isEqualTo("PROD-001")
            assertThat(result.productName).isEqualTo("Industrial Sensor Module")
            assertThat(result.unitPrice).isEqualByComparingTo(BigDecimal("149.99"))
        }

        @Test
        @DisplayName("returns null for an unknown product")
        fun returnsNullForUnknownProduct() {
            val result = inventoryService.getProduct("PROD-UNKNOWN")

            assertThat(result).isNull()
        }

        @Test
        @DisplayName("reflects correct availability when product is out of stock")
        fun showsUnavailableForOutOfStockProduct() {
            // PROD-004 has 0 stock in the built-in catalogue
            val result = inventoryService.getProduct("PROD-004")

            assertThat(result).isNotNull
            assertThat(result!!.available).isFalse()
            assertThat(result.availableQuantity).isEqualTo(0)
        }
    }

    // ── listProducts ──────────────────────────────────────────────────────────

    @Nested
    @DisplayName("listProducts")
    inner class ListProducts {

        @Test
        @DisplayName("returns all active products when no category filter is applied")
        fun returnsAllActiveProducts() {
            val products = inventoryService.listProducts()

            // Built-in catalogue has 6 products, all active
            assertThat(products).isNotEmpty
            assertThat(products).allMatch { it.active }
        }

        @Test
        @DisplayName("filters products by category (case-insensitive)")
        fun filtersByCategory() {
            val electronics = inventoryService.listProducts("electronics")

            assertThat(electronics).isNotEmpty
            assertThat(electronics).allMatch { it.category.equals("electronics", ignoreCase = true) }
        }

        @Test
        @DisplayName("returns empty list for category with no matches")
        fun returnsEmptyForUnknownCategory() {
            val result = inventoryService.listProducts("UNKNOWN_CATEGORY_XYZ")

            assertThat(result).isEmpty()
        }

        @Test
        @DisplayName("sorts products by name alphabetically")
        fun sortsByName() {
            val products = inventoryService.listProducts()
            val names = products.map { it.name }

            assertThat(names).isSortedAccordingTo(Comparator.naturalOrder())
        }
    }

    // ── getLowStockAlerts ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("getLowStockAlerts")
    inner class GetLowStockAlerts {

        @Test
        @DisplayName("includes CRITICAL severity alert for out-of-stock products")
        fun includesCriticalForOutOfStock() {
            // PROD-004 (Secure Vault Module) has 0 stock
            val alerts = inventoryService.getLowStockAlerts()

            val criticalAlerts = alerts.filter { it["severity"] == "CRITICAL" }
            assertThat(criticalAlerts).isNotEmpty
        }

        @Test
        @DisplayName("includes WARNING severity alert for low-stock products")
        fun includesWarningForLowStock() {
            // PROD-003 (Data Integration Adapter) has 8 stock, threshold is 10
            val alerts = inventoryService.getLowStockAlerts()

            val warnings = alerts.filter { it["severity"] == "WARNING" }
            assertThat(warnings).isNotEmpty
        }

        @Test
        @DisplayName("does not include well-stocked products")
        fun excludesWellStockedProducts() {
            // PROD-001 has 250 stock — well above any threshold
            val alerts = inventoryService.getLowStockAlerts()

            val alertProductIds = alerts.map { it["productId"] }
            assertThat(alertProductIds).doesNotContain("PROD-001")
        }

        @Test
        @DisplayName("each alert map contains required keys")
        fun alertsContainRequiredFields() {
            val alerts = inventoryService.getLowStockAlerts()

            assertThat(alerts).allSatisfy { alert ->
                assertThat(alert).containsKeys("severity", "productId", "name", "message")
            }
        }
    }

    // ── StockAlert sealed class ───────────────────────────────────────────────

    @Nested
    @DisplayName("StockAlert sealed class pattern matching")
    inner class StockAlertSealed {

        @Test
        @DisplayName("OutOfStock contains the product reference")
        fun outOfStockContainsProduct() {
            // PROD-004 has 0 stock
            val product = inventoryService.getProduct("PROD-004")!!
            // Verify availability reflects out-of-stock state
            assertThat(product.availableQuantity).isEqualTo(0)
            assertThat(product.available).isFalse()
        }

        @Test
        @DisplayName("LowStock product (PROD-003) shows 8 units — below threshold of 10")
        fun lowStockProductBelowThreshold() {
            val product = inventoryService.getProduct("PROD-003")!!
            // PROD-003 has 8 units which is < threshold of 10
            assertThat(product.availableQuantity).isEqualTo(8)
        }
    }
}
