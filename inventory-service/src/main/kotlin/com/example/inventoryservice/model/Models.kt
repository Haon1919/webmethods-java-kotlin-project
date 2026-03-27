package com.example.inventoryservice.model

import java.math.BigDecimal
import java.time.Instant

/**
 * Kotlin DATA CLASSES — the killer feature compared to Java.
 *
 * In Java (webMethods Java service style), a model class needs:
 *   - private fields
 *   - public constructor
 *   - getters/setters
 *   - equals(), hashCode(), toString()
 *   - builder pattern (often Lombok)
 *
 * In Kotlin, ONE LINE does all of that:
 *   data class Product(val id: String, val name: String)
 *
 * The compiler auto-generates: equals, hashCode, toString, copy().
 * 'val' = immutable (like final), 'var' = mutable.
 * '?' suffix means nullable — like Optional<> but built into the type system.
 */

data class Product(
    val productId: String,
    val name: String,
    val description: String?,
    val category: String,
    val unitPrice: BigDecimal,
    val stockQuantity: Int,
    val warehouse: String,
    val sku: String,
    val active: Boolean = true,
    val lastUpdated: Instant = Instant.now()
)

/**
 * Validation request from the order-service.
 * Note: using 'data class' for request bodies — Kotlin handles the JSON
 * deserialization the same way Jackson does in Java, but with less code.
 */
data class ValidationRequest(
    val items: List<ValidationItem>
)

data class ValidationItem(
    val productId: String,
    val quantity: Int
)

/**
 * Response model.
 * The 'copy()' function (auto-generated for data classes) lets you create
 * modified copies immutably — great for transformation pipelines.
 *
 * Example:
 *   val updated = original.copy(availableQuantity = 100)
 */
data class InventoryCheckResponse(
    val allAvailable: Boolean,
    val items: List<ItemAvailability>,
    val message: String? = null
)

data class ItemAvailability(
    val productId: String,
    val productName: String,
    val requestedQuantity: Int,
    val availableQuantity: Int,
    val available: Boolean,
    val unitPrice: BigDecimal
)

/**
 * Stock alert model — demonstrates a sealed class.
 * Sealed classes are like Java's abstract class + a finite set of subclasses,
 * but exhaustively checkable in when() expressions (like a type-safe switch).
 */
sealed class StockAlert {
    data class LowStock(val product: Product, val threshold: Int) : StockAlert()
    data class OutOfStock(val product: Product) : StockAlert()
    data class Replenished(val product: Product, val addedQuantity: Int) : StockAlert()
}

/**
 * API Error response — mirrors what the order-service expects.
 */
data class ApiError(
    val status: Int,
    val error: String,
    val message: String,
    val timestamp: Instant = Instant.now()
)
