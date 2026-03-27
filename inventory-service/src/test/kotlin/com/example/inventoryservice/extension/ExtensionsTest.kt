package com.example.inventoryservice.extension

import com.example.inventoryservice.TestFixtures
import com.example.inventoryservice.model.StockAlert
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.math.BigDecimal

/**
 * Unit tests for all extension functions in Extensions.kt.
 *
 * Extension function tests are pure unit tests — no Spring context, no mocks,
 * just input/output assertions. This keeps them very fast.
 *
 * Testing extension functions explicitly is important because they're often
 * used as building blocks by InventoryService; any bug here propagates broadly.
 */
@DisplayName("Extension functions")
class ExtensionsTest {

    // ── isLowStock() ──────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Product.isLowStock()")
    inner class IsLowStock {

        @Test
        @DisplayName("returns false when stock is above threshold")
        fun falseWhenAboveThreshold() {
            val product = TestFixtures.product(stockQuantity = 100)
            assertThat(product.isLowStock(threshold = 10)).isFalse()
        }

        @Test
        @DisplayName("returns true when stock equals threshold")
        fun trueWhenEqualsThreshold() {
            val product = TestFixtures.product(stockQuantity = 10)
            assertThat(product.isLowStock(threshold = 10)).isTrue()
        }

        @Test
        @DisplayName("returns true when stock is between 1 and threshold")
        fun trueWhenBetweenOneAndThreshold() {
            val product = TestFixtures.product(stockQuantity = 5)
            assertThat(product.isLowStock(threshold = 10)).isTrue()
        }

        @Test
        @DisplayName("returns false when stock is 0 (that's out-of-stock, not low-stock)")
        fun falseWhenStockIsZero() {
            val product = TestFixtures.product(stockQuantity = 0)
            assertThat(product.isLowStock(threshold = 10)).isFalse()
        }

        @Test
        @DisplayName("uses default threshold of 10 when not specified")
        fun usesDefaultThresholdOfTen() {
            val product = TestFixtures.product(stockQuantity = 7)
            // No threshold argument → defaults to 10
            assertThat(product.isLowStock()).isTrue()
        }

        @ParameterizedTest(name = "stock={0}, threshold=10 → isLowStock=true")
        @ValueSource(ints = [1, 5, 9, 10])
        @DisplayName("returns true for stock in range [1, threshold]")
        fun trueForRangeOneToThreshold(stock: Int) {
            val product = TestFixtures.product(stockQuantity = stock)
            assertThat(product.isLowStock(10)).isTrue()
        }

        @ParameterizedTest(name = "stock={0}, threshold=10 → isLowStock=false")
        @ValueSource(ints = [0, 11, 50, 1000])
        @DisplayName("returns false for stock outside range [1, threshold]")
        fun falseForStockOutsideRange(stock: Int) {
            val product = TestFixtures.product(stockQuantity = stock)
            assertThat(product.isLowStock(10)).isFalse()
        }
    }

    // ── isOutOfStock() ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Product.isOutOfStock()")
    inner class IsOutOfStock {

        @Test
        @DisplayName("returns true when stockQuantity is 0")
        fun trueWhenZero() {
            val product = TestFixtures.product(stockQuantity = 0)
            assertThat(product.isOutOfStock()).isTrue()
        }

        @Test
        @DisplayName("returns false when stockQuantity is positive")
        fun falseWhenPositive() {
            val product = TestFixtures.product(stockQuantity = 1)
            assertThat(product.isOutOfStock()).isFalse()
        }

        @Test
        @DisplayName("treats negative stock as out-of-stock (defensive check)")
        fun trueWhenNegative() {
            val product = TestFixtures.product(stockQuantity = -5)
            assertThat(product.isOutOfStock()).isTrue()
        }
    }

    // ── toItemAvailability() ──────────────────────────────────────────────────

    @Nested
    @DisplayName("Product.toItemAvailability()")
    inner class ToItemAvailability {

        @Test
        @DisplayName("maps productId, name, unitPrice correctly")
        fun mapsProductFields() {
            val product = TestFixtures.product(
                productId = "PROD-TEST",
                name = "Test Widget",
                unitPrice = BigDecimal("99.99"),
                stockQuantity = 50
            )

            val result = product.toItemAvailability(requestedQuantity = 5)

            assertThat(result.productId).isEqualTo("PROD-TEST")
            assertThat(result.productName).isEqualTo("Test Widget")
            assertThat(result.unitPrice).isEqualByComparingTo(BigDecimal("99.99"))
        }

        @Test
        @DisplayName("sets available=true when requested <= stock")
        fun availableWhenRequestedLessThanStock() {
            val product = TestFixtures.product(stockQuantity = 100)
            val result = product.toItemAvailability(requestedQuantity = 50)
            assertThat(result.available).isTrue()
        }

        @Test
        @DisplayName("sets available=true when requested == stock (exact)")
        fun availableWhenRequestedEqualsStock() {
            val product = TestFixtures.product(stockQuantity = 10)
            val result = product.toItemAvailability(requestedQuantity = 10)
            assertThat(result.available).isTrue()
        }

        @Test
        @DisplayName("sets available=false when requested > stock")
        fun unavailableWhenRequestedExceedsStock() {
            val product = TestFixtures.product(stockQuantity = 3)
            val result = product.toItemAvailability(requestedQuantity = 5)
            assertThat(result.available).isFalse()
        }

        @Test
        @DisplayName("sets available=false when stock is 0")
        fun unavailableWhenOutOfStock() {
            val product = TestFixtures.product(stockQuantity = 0)
            val result = product.toItemAvailability(requestedQuantity = 1)
            assertThat(result.available).isFalse()
        }

        @Test
        @DisplayName("copies availableQuantity from product's stockQuantity")
        fun copiesAvailableQuantity() {
            val product = TestFixtures.product(stockQuantity = 42)
            val result = product.toItemAvailability(requestedQuantity = 1)
            assertThat(result.availableQuantity).isEqualTo(42)
        }

        @Test
        @DisplayName("stores requested quantity in ItemAvailability")
        fun storesRequestedQuantity() {
            val product = TestFixtures.product(stockQuantity = 100)
            val result = product.toItemAvailability(requestedQuantity = 7)
            assertThat(result.requestedQuantity).isEqualTo(7)
        }
    }

    // ── stockAlert() ──────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Product.stockAlert()")
    inner class StockAlertExtension {

        @Test
        @DisplayName("returns OutOfStock alert when stock is 0")
        fun returnsOutOfStockWhenZero() {
            val product = TestFixtures.product(stockQuantity = 0)
            val alert = product.stockAlert(threshold = 10)
            assertThat(alert).isInstanceOf(StockAlert.OutOfStock::class.java)
        }

        @Test
        @DisplayName("OutOfStock alert holds reference to the product")
        fun outOfStockHoldsProduct() {
            val product = TestFixtures.product(productId = "PROD-OOS", stockQuantity = 0)
            val alert = product.stockAlert(threshold = 10) as StockAlert.OutOfStock
            assertThat(alert.product.productId).isEqualTo("PROD-OOS")
        }

        @Test
        @DisplayName("returns LowStock alert when stock is between 1 and threshold")
        fun returnsLowStockWhenBelowThreshold() {
            val product = TestFixtures.product(stockQuantity = 5)
            val alert = product.stockAlert(threshold = 10)
            assertThat(alert).isInstanceOf(StockAlert.LowStock::class.java)
        }

        @Test
        @DisplayName("LowStock alert carries the threshold value")
        fun lowStockCarriesThreshold() {
            val product = TestFixtures.product(stockQuantity = 5)
            val alert = product.stockAlert(threshold = 10) as StockAlert.LowStock
            assertThat(alert.threshold).isEqualTo(10)
            assertThat(alert.product.stockQuantity).isEqualTo(5)
        }

        @Test
        @DisplayName("returns null when stock is above threshold (no alert needed)")
        fun returnsNullWhenHealthyStock() {
            val product = TestFixtures.product(stockQuantity = 100)
            val alert = product.stockAlert(threshold = 10)
            assertThat(alert).isNull()
        }

        @Test
        @DisplayName("uses default threshold of 10 when not specified")
        fun usesDefaultThreshold() {
            val product = TestFixtures.product(stockQuantity = 8)
            // Expect LowStock with default threshold
            assertThat(product.stockAlert()).isInstanceOf(StockAlert.LowStock::class.java)
        }

        @ParameterizedTest(name = "stock={0} → OutOfStock")
        @ValueSource(ints = [0, -1])
        @DisplayName("returns OutOfStock for zero or negative stock")
        fun outOfStockForZeroOrNegative(stock: Int) {
            val product = TestFixtures.product(stockQuantity = stock)
            assertThat(product.stockAlert(10)).isInstanceOf(StockAlert.OutOfStock::class.java)
        }
    }

    // ── toCurrencyAmount() ────────────────────────────────────────────────────

    @Nested
    @DisplayName("BigDecimal.toCurrencyAmount()")
    inner class ToCurrencyAmount {

        @Test
        @DisplayName("rounds to exactly 2 decimal places")
        fun roundsTo2DecimalPlaces() {
            val result = BigDecimal("149.9999").toCurrencyAmount()
            assertThat(result.scale()).isEqualTo(2)
        }

        @Test
        @DisplayName("rounds up correctly using HALF_UP")
        fun roundsUpHalfUp() {
            // 149.995 → 150.00 with HALF_UP
            val result = BigDecimal("149.995").toCurrencyAmount()
            assertThat(result).isEqualByComparingTo(BigDecimal("150.00"))
        }

        @Test
        @DisplayName("leaves exact 2-decimal values unchanged")
        fun leavesExactValuesUnchanged() {
            val result = BigDecimal("149.99").toCurrencyAmount()
            assertThat(result).isEqualByComparingTo(BigDecimal("149.99"))
        }

        @Test
        @DisplayName("handles zero correctly")
        fun handlesZero() {
            val result = BigDecimal.ZERO.toCurrencyAmount()
            assertThat(result).isEqualByComparingTo(BigDecimal("0.00"))
            assertThat(result.scale()).isEqualTo(2)
        }

        @Test
        @DisplayName("handles large values without precision loss")
        fun handlesLargeValues() {
            val result = BigDecimal("999999.999").toCurrencyAmount()
            assertThat(result).isEqualByComparingTo(BigDecimal("1000000.00"))
        }
    }

    // ── List<Product>.findBySku() ─────────────────────────────────────────────

    @Nested
    @DisplayName("List<Product>.findBySku()")
    inner class FindBySku {

        @Test
        @DisplayName("finds product with matching SKU (case-insensitive)")
        fun findsByCaseInsensitiveSku() {
            val products = listOf(
                TestFixtures.product(sku = "ISM-TEST-001"),
                TestFixtures.product(productId = "PROD-002", sku = "NGC-ENT-002")
            )

            val found = products.findBySku("ism-test-001")

            assertThat(found).isNotNull
            assertThat(found!!.sku).isEqualTo("ISM-TEST-001")
        }

        @Test
        @DisplayName("returns null when no product matches the SKU")
        fun returnsNullWhenNotFound() {
            val products = listOf(TestFixtures.product(sku = "ISM-TEST-001"))

            val found = products.findBySku("NONEXISTENT-SKU")

            assertThat(found).isNull()
        }

        @Test
        @DisplayName("returns null for empty list")
        fun returnsNullForEmptyList() {
            val found = emptyList<com.example.inventoryservice.model.Product>().findBySku("ANY")
            assertThat(found).isNull()
        }
    }

    // ── String.toProductId() ──────────────────────────────────────────────────

    @Nested
    @DisplayName("String.toProductId()")
    inner class ToProductId {

        @Test
        @DisplayName("prefixes with PROD- and uppercases the string")
        fun prefixesAndUppercases() {
            val result = "widget".toProductId()
            assertThat(result).isEqualTo("PROD-WIDGET")
        }

        @Test
        @DisplayName("replaces spaces with hyphens")
        fun replacesSpacesWithHyphens() {
            val result = "widget module".toProductId()
            assertThat(result).isEqualTo("PROD-WIDGET-MODULE")
        }

        @Test
        @DisplayName("handles already-uppercase input")
        fun handlesUppercaseInput() {
            val result = "SENSOR".toProductId()
            assertThat(result).isEqualTo("PROD-SENSOR")
        }
    }
}
