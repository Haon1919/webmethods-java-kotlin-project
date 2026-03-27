package com.example.inventoryservice.extension

import com.example.inventoryservice.model.ItemAvailability
import com.example.inventoryservice.model.Product
import com.example.inventoryservice.model.StockAlert
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * EXTENSION FUNCTIONS — one of Kotlin's most powerful features.
 *
 * Extension functions let you add new functions to existing classes
 * WITHOUT modifying them or subclassing them.
 *
 * In webMethods, you might do this by creating utility services that
 * wrap or adapt another service's output. In Kotlin, you can add
 * methods directly to existing types — even ones from libraries.
 *
 * Syntax: fun TypeName.functionName(params): ReturnType { ... }
 * Inside the function, 'this' refers to the instance.
 */

/**
 * Adds isLowStock() method to Product — as if Product had it natively.
 */
fun Product.isLowStock(threshold: Int = 10): Boolean {
    return this.stockQuantity in 1..threshold
}

/**
 * Adds isOutOfStock() method to Product.
 */
fun Product.isOutOfStock(): Boolean = this.stockQuantity <= 0

/**
 * Converts a Product to an ItemAvailability response for a given requested quantity.
 * This is a transformation function — like a webMethods map step, but as a method
 * on the source type.
 */
fun Product.toItemAvailability(requestedQuantity: Int): ItemAvailability {
    return ItemAvailability(
        productId = this.productId,
        productName = this.name,
        requestedQuantity = requestedQuantity,
        availableQuantity = this.stockQuantity,
        available = this.stockQuantity >= requestedQuantity,
        unitPrice = this.unitPrice
    )
}

/**
 * Gets the stock alert status for a product (if any).
 * Returns null if stock is healthy.
 *
 * Note the 'when' expression — Kotlin's exhaustive switch.
 * Unlike Java's switch, it's an expression (returns a value).
 */
fun Product.stockAlert(threshold: Int = 10): StockAlert? = when {
    isOutOfStock() -> StockAlert.OutOfStock(this)
    isLowStock(threshold) -> StockAlert.LowStock(this, threshold)
    else -> null
}

/**
 * Extension function on BigDecimal for currency rounding.
 * Adding a method to a Java standard library class!
 */
fun BigDecimal.toCurrencyAmount(): BigDecimal =
    this.setScale(2, RoundingMode.HALF_UP)

/**
 * Extension function on List<Product> to find by SKU.
 * Adds a method to List when it contains Products.
 */
fun List<Product>.findBySku(sku: String): Product? =
    this.firstOrNull { it.sku.equals(sku, ignoreCase = true) }

/**
 * Extension on String to create a formatted product ID.
 */
fun String.toProductId(): String = "PROD-${this.uppercase().replace(" ", "-")}"
