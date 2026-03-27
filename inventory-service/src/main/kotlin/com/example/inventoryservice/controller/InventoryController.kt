package com.example.inventoryservice.controller

import com.example.inventoryservice.model.*
import com.example.inventoryservice.service.InventoryService
import jakarta.validation.Valid
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

/**
 * Inventory REST Controller — the Kotlin way.
 *
 * Compared to the Java OrderController, notice:
 * - No explicit 'public' modifiers (Kotlin default is public)
 * - Constructor injection without @Autowired (Kotlin primary constructors)
 * - Concise ResponseEntity usage
 * - String templates in log messages
 * - 'runBlocking' bridges coroutines to regular function calls
 *   (in production, use Spring's coroutine support with suspend endpoints)
 */
@RestController
@RequestMapping("/inventory")
class InventoryController(
    private val inventoryService: InventoryService
) {
    private val log = LoggerFactory.getLogger(InventoryController::class.java)

    /**
     * POST /inventory/validate
     * Called by order-service to check if items are available.
     *
     * 'runBlocking' launches a coroutine and blocks until complete.
     * This bridges the coroutine-based InventoryService to the
     * synchronous Spring MVC servlet model.
     *
     * For full async behavior, you'd use Spring WebFlux with suspend endpoints.
     */
    @PostMapping("/validate")
    fun validateInventory(@Valid @RequestBody request: ValidationRequest): ResponseEntity<InventoryCheckResponse> {
        log.info("POST /inventory/validate - ${request.items.size} items")

        val response = runBlocking {
            inventoryService.validateInventory(request)
        }

        return ResponseEntity.ok(response)
    }

    /**
     * GET /inventory/{productId}
     * Get details for a specific product.
     *
     * Note: 'let' is a scope function. The '?.' safe-call combined with 'let'
     * means: "if product is not null, apply this transformation; otherwise null"
     */
    @GetMapping("/{productId}")
    fun getProduct(@PathVariable productId: String): ResponseEntity<ItemAvailability> {
        log.debug("GET /inventory/$productId")

        val product = inventoryService.getProduct(productId)
            ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(product)
    }

    /**
     * GET /inventory?category=electronics
     * List all products, optionally filtered by category.
     */
    @GetMapping
    fun listProducts(
        @RequestParam(required = false) category: String?
    ): ResponseEntity<List<Product>> {
        log.debug("GET /inventory - category filter: $category")
        val products = inventoryService.listProducts(category)
        return ResponseEntity.ok(products)
    }

    /**
     * GET /inventory/alerts/low-stock
     * Returns products with low or zero stock — useful for ops monitoring.
     *
     * In webMethods, you might expose this as a monitoring service or
     * trigger alerts via pub.flow.  Here it's a simple REST endpoint.
     */
    @GetMapping("/alerts/low-stock")
    fun getLowStockAlerts(): ResponseEntity<List<Map<String, Any>>> {
        log.info("GET /inventory/alerts/low-stock")
        val alerts = inventoryService.getLowStockAlerts()
        return ResponseEntity.ok(alerts)
    }

    /**
     * GET /inventory/health
     */
    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(mapOf(
            "status" to "UP",
            "service" to "inventory-service",
            "language" to "Kotlin",
            "version" to "1.0.0"
        ))
    }
}
