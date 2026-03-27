package com.example.inventoryservice

import com.example.inventoryservice.model.*
import java.math.BigDecimal
import java.time.Instant

/**
 * Kotlin test data builders using named parameters and default values.
 *
 * Kotlin's named parameters eliminate the "what does this boolean mean?" problem
 * common in Java builder patterns. Every field at the call site is self-documenting.
 */
object TestFixtures {

    // ── Product ───────────────────────────────────────────────────────────────

    fun product(
        productId: String = "PROD-001",
        name: String = "Industrial Sensor Module",
        description: String? = "A test product",
        category: String = "electronics",
        unitPrice: BigDecimal = BigDecimal("149.99"),
        stockQuantity: Int = 100,
        warehouse: String = "WH-MAIN",
        sku: String = "ISM-TEST-001",
        active: Boolean = true
    ) = Product(
        productId = productId,
        name = name,
        description = description,
        category = category,
        unitPrice = unitPrice,
        stockQuantity = stockQuantity,
        warehouse = warehouse,
        sku = sku,
        active = active,
        lastUpdated = Instant.now()
    )

    fun outOfStockProduct(productId: String = "PROD-OOS") =
        product(productId = productId, stockQuantity = 0, name = "Out of Stock Product")

    fun lowStockProduct(productId: String = "PROD-LOW", threshold: Int = 10) =
        product(productId = productId, stockQuantity = threshold - 1, name = "Low Stock Product")

    fun wellStockedProduct(productId: String = "PROD-OK", qty: Int = 500) =
        product(productId = productId, stockQuantity = qty, name = "Well Stocked Product")

    fun inactiveProduct(productId: String = "PROD-INACTIVE") =
        product(productId = productId, active = false, name = "Inactive Product")

    // ── ValidationRequest ─────────────────────────────────────────────────────

    fun validationRequest(vararg items: Pair<String, Int>): ValidationRequest {
        return ValidationRequest(
            items = items.map { (productId, qty) -> ValidationItem(productId, qty) }
        )
    }

    fun singleItemRequest(productId: String = "PROD-001", quantity: Int = 1) =
        ValidationRequest(items = listOf(ValidationItem(productId, quantity)))

    // ── ItemAvailability ──────────────────────────────────────────────────────

    fun availableItem(
        productId: String = "PROD-001",
        requestedQty: Int = 1,
        availableQty: Int = 100
    ) = ItemAvailability(
        productId = productId,
        productName = "Product $productId",
        requestedQuantity = requestedQty,
        availableQuantity = availableQty,
        available = true,
        unitPrice = BigDecimal("149.99")
    )

    fun unavailableItem(
        productId: String = "PROD-OOS",
        requestedQty: Int = 5,
        availableQty: Int = 0
    ) = ItemAvailability(
        productId = productId,
        productName = "Product $productId",
        requestedQuantity = requestedQty,
        availableQuantity = availableQty,
        available = false,
        unitPrice = BigDecimal.ZERO
    )

    // ── Mixed scenarios ───────────────────────────────────────────────────────

    /** Returns a list of products covering all stock alert scenarios */
    fun diverseCatalog(): List<Product> = listOf(
        outOfStockProduct("PROD-OOS"),
        lowStockProduct("PROD-LOW"),
        wellStockedProduct("PROD-OK"),
        inactiveProduct("PROD-INACTIVE")
    )
}
