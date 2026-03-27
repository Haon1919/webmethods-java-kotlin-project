package com.example.inventoryservice.service

import com.example.inventoryservice.extension.*
import com.example.inventoryservice.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap

/**
 * Inventory business logic service — written in Kotlin.
 *
 * Key Kotlin concepts demonstrated here:
 *
 * 1. COROUTINES: Kotlin's lightweight concurrency model.
 *    Instead of CompletableFuture (Java) or callbacks, you write
 *    sequential-looking code that's actually async.
 *    'suspend fun' = can be paused without blocking a thread.
 *    'withContext(Dispatchers.IO)' = run on IO thread pool.
 *    'async { }' = start a coroutine, 'await()' = wait for result.
 *
 * 2. NAMED PARAMETERS: Call functions with parameter names for clarity.
 *    Java: new Product("PROD-001", "Widget", null, "electronics", ...)
 *    Kotlin: Product(productId = "PROD-001", name = "Widget", ...)
 *
 * 3. NULL SAFETY: '?' marks nullable types, '?.' is safe-call (returns null
 *    if receiver is null), '?:' is Elvis operator (default if null).
 *
 * 4. LAMBDA EXPRESSIONS: More concise than Java's lambda syntax.
 *    Java:  items.stream().filter(i -> i.isActive()).collect(...)
 *    Kotlin: items.filter { it.active }
 *
 * 5. SCOPE FUNCTIONS: let, apply, run, also, with — convenient ways to
 *    work with objects without repeating variable names.
 */
@Service
class InventoryService(
    @Value("\${inventory.low-stock-threshold:10}") private val lowStockThreshold: Int,
    @Value("\${inventory.default-warehouse:WH-MAIN}") private val defaultWarehouse: String
) {

    private val log = LoggerFactory.getLogger(InventoryService::class.java)

    // In-memory product catalog — initialized with realistic sample data
    private val catalog: ConcurrentHashMap<String, Product> = ConcurrentHashMap(
        buildSampleCatalog()
    )

    /**
     * Validates a list of items for availability.
     *
     * COROUTINES DEMO: We use 'async' to check each item concurrently,
     * then 'awaitAll()' to collect results. In Java, you'd use
     * CompletableFuture.allOf() — same concept, but much more readable.
     *
     * 'suspend' means this function can be called from a coroutine context.
     * The Spring controller uses 'runBlocking' or suspend endpoints to call it.
     */
    suspend fun validateInventory(request: ValidationRequest): InventoryCheckResponse {
        log.info("Validating inventory for ${request.items.size} items")

        // Run all inventory checks concurrently using coroutines
        val availabilityResults = withContext(Dispatchers.IO) {
            request.items.map { item ->
                async {
                    checkSingleItem(item)
                }
            }.awaitAll()
        }

        val allAvailable = availabilityResults.all { it.available }

        // Kotlin's string templates — cleaner than String.format()
        val message = if (allAvailable) {
            "All ${availabilityResults.size} items are available"
        } else {
            val unavailableCount = availabilityResults.count { !it.available }
            "$unavailableCount of ${availabilityResults.size} items have insufficient stock"
        }

        log.info("Validation complete: allAvailable=$allAvailable")
        return InventoryCheckResponse(
            allAvailable = allAvailable,
            items = availabilityResults,
            message = message
        )
    }

    /**
     * Gets a product by ID.
     * Uses extension function 'toItemAvailability()' defined in Extensions.kt.
     *
     * Note the Elvis operator '?:' — returns the right side if left is null.
     * Java equivalent: product != null ? product.toAvailability(1) : null
     */
    fun getProduct(productId: String): ItemAvailability? {
        log.debug("Looking up product: $productId")
        val product = catalog[productId]

        // Using extension function from Extensions.kt
        return product?.toItemAvailability(requestedQuantity = 1)
    }

    /**
     * Lists all products, optionally filtered by category.
     *
     * Kotlin collection operations are much more concise than Java streams.
     * No .stream() needed — these are built into Kotlin's collections.
     */
    fun listProducts(category: String? = null): List<Product> {
        return catalog.values
            .filter { it.active }
            .filter { category == null || it.category.equals(category, ignoreCase = true) }
            .sortedBy { it.name }
    }

    /**
     * Gets products with low stock alerts.
     * Demonstrates using extension functions and sealed class pattern matching.
     */
    fun getLowStockAlerts(): List<Map<String, Any>> {
        return catalog.values
            .mapNotNull { product ->
                // 'stockAlert()' is an extension function we defined in Extensions.kt
                product.stockAlert(lowStockThreshold)
            }
            .map { alert ->
                // 'when' as an expression — like switch but returns a value
                when (alert) {
                    is StockAlert.OutOfStock -> mapOf(
                        "severity" to "CRITICAL",
                        "productId" to alert.product.productId,
                        "name" to alert.product.name,
                        "stockQuantity" to alert.product.stockQuantity,
                        "message" to "OUT OF STOCK"
                    )
                    is StockAlert.LowStock -> mapOf(
                        "severity" to "WARNING",
                        "productId" to alert.product.productId,
                        "name" to alert.product.name,
                        "stockQuantity" to alert.product.stockQuantity,
                        "threshold" to alert.threshold,
                        "message" to "Low stock — only ${alert.product.stockQuantity} remaining"
                    )
                    is StockAlert.Replenished -> mapOf(
                        "severity" to "INFO",
                        "productId" to alert.product.productId,
                        "name" to alert.product.name,
                        "addedQuantity" to alert.addedQuantity,
                        "message" to "Replenished"
                    )
                }
            }
    }

    // --- Private helpers ---

    private fun checkSingleItem(item: ValidationItem): ItemAvailability {
        val product = catalog[item.productId]

        return if (product == null) {
            log.warn("Product not found in catalog: ${item.productId}")
            ItemAvailability(
                productId = item.productId,
                productName = "Unknown Product",
                requestedQuantity = item.quantity,
                availableQuantity = 0,
                available = false,
                unitPrice = BigDecimal.ZERO
            )
        } else {
            // Using extension function from Extensions.kt
            product.toItemAvailability(item.quantity).also { result ->
                log.debug("Item check ${item.productId}: requested=${item.quantity}, available=${product.stockQuantity}, ok=${result.available}")
            }
        }
    }

    /**
     * Builds sample catalog data.
     *
     * Demonstrates Kotlin's 'apply' scope function:
     *   obj.apply { ... } runs the block with 'this' = obj, then returns obj
     *
     * Also shows 'mapOf' and 'listOf' — Kotlin's concise collection literals.
     * Java: new HashMap<>() followed by put() calls.
     * Kotlin: mapOf("key" to "value") — the 'to' infix creates a Pair.
     */
    private fun buildSampleCatalog(): Map<String, Product> {
        val products = listOf(
            Product(
                productId = "PROD-001",
                name = "Industrial Sensor Module",
                description = "High-precision IoT sensor for industrial monitoring",
                category = "electronics",
                unitPrice = BigDecimal("149.99"),
                stockQuantity = 250,
                warehouse = defaultWarehouse,
                sku = "ISM-2024-001"
            ),
            Product(
                productId = "PROD-002",
                name = "Network Gateway Controller",
                description = "Enterprise-grade network routing gateway",
                category = "networking",
                unitPrice = BigDecimal("899.00"),
                stockQuantity = 45,
                warehouse = defaultWarehouse,
                sku = "NGC-ENT-002"
            ),
            Product(
                productId = "PROD-003",
                name = "Data Integration Adapter",
                description = "Legacy system integration adapter with REST/SOAP support",
                category = "integration",
                unitPrice = BigDecimal("2499.00"),
                stockQuantity = 8,
                warehouse = defaultWarehouse,
                sku = "DIA-WM-003"
            ),
            Product(
                productId = "PROD-004",
                name = "Secure Vault Module",
                description = "Hardware security module for key management",
                category = "security",
                unitPrice = BigDecimal("3200.00"),
                stockQuantity = 0,
                warehouse = defaultWarehouse,
                sku = "SVM-HSM-004"
            ),
            Product(
                productId = "PROD-005",
                name = "Message Broker Node",
                description = "Distributed message broker for high-throughput integration",
                category = "integration",
                unitPrice = BigDecimal("1750.50"),
                stockQuantity = 120,
                warehouse = defaultWarehouse,
                sku = "MBN-DIST-005"
            ),
            Product(
                productId = "PROD-006",
                name = "Monitoring Dashboard License",
                description = "Annual license for integration monitoring suite",
                category = "software",
                unitPrice = BigDecimal("4999.00"),
                stockQuantity = 999,
                warehouse = "DIGITAL",
                sku = "MDL-ANN-006"
            )
        )

        // 'associate' creates a Map<K, V> from a list by transforming each element
        // to a Pair. Equivalent to Java's Collectors.toMap()
        return products.associateBy { it.productId }
    }
}
