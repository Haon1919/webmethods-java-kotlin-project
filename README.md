# Order Processing Integration System
## A Complete webMethods → Spring Boot Learning Project

This project demonstrates how to transition from webMethods Integration Server to standalone Java/Kotlin Spring Boot microservices. It implements an **Order Processing Integration System** with two microservices that communicate via REST APIs.

---

## Overview

### What You'll Learn

1. **Spring Boot Architecture** — How to replace webMethods IS packages with standalone Spring Boot applications
2. **REST APIs in Java** — Replacing web services adapters and REST resource descriptors
3. **Kotlin & Functional Programming** — Modern JVM language for concise, expressive code
4. **Microservices Communication** — HTTP client patterns for inter-service calls (like webMethods HTTP adapter invokes)
5. **Error Handling & Validation** — Global exception handlers and Bean Validation (replacing IS validatePipeline)
6. **Configuration Management** — External configuration via YAML (like IS global variables)
7. **Containerization** — Docker and Docker Compose (like webMethods Docker deployment)

### Project Structure

```
webmethods-java-kotlin-project/
├── docker-compose.yml              # Start both services with one command
├── order-service/                  # Java Spring Boot service
│   ├── pom.xml                     # Maven dependencies (like IS package imports)
│   ├── Dockerfile                  # Container build definition
│   └── src/main/
│       ├── java/com/example/orderservice/
│       │   ├── OrderServiceApplication.java    # Entry point
│       │   ├── config/AppConfig.java           # Spring bean configuration
│       │   ├── controller/OrderController.java # REST endpoints
│       │   ├── service/
│       │   │   ├── OrderService.java           # Business logic
│       │   │   └── InventoryClient.java        # HTTP client
│       │   ├── model/
│       │   │   ├── Order.java                  # Domain model
│       │   │   ├── OrderItem.java
│       │   │   └── OrderStatus.java
│       │   ├── dto/                            # Request/Response objects
│       │   │   ├── OrderRequest.java
│       │   │   ├── OrderResponse.java
│       │   │   ├── TransformRequest.java
│       │   │   ├── TransformResponse.java
│       │   │   └── ...
│       │   └── exception/
│       │       ├── GlobalExceptionHandler.java # Centralized error handling
│       │       ├── OrderNotFoundException.java
│       │       └── InventoryException.java
│       └── resources/
│           ├── application.yml                 # Configuration
│           └── logback-spring.xml              # Logging setup
│
└── inventory-service/              # Kotlin Spring Boot service
    ├── build.gradle.kts            # Gradle dependencies (Kotlin DSL)
    ├── Dockerfile
    └── src/main/
        ├── kotlin/com/example/inventoryservice/
        │   ├── InventoryServiceApplication.kt  # Entry point
        │   ├── controller/InventoryController.kt
        │   ├── service/InventoryService.kt     # Business logic with coroutines
        │   ├── model/Models.kt                 # Data classes & sealed classes
        │   ├── extension/Extensions.kt         # Kotlin extension functions
        │   └── exception/GlobalExceptionHandler.kt
        └── resources/
            └── application.yml
```

---

## Concepts: webMethods → Spring Boot Mapping

### 1. IS Package → Spring Boot Application

| webMethods | Spring Boot |
|-----------|------------|
| Integration Server Package | Spring Boot Application (fat JAR) |
| Package reload | Restart application |
| IS global variables | `application.yml` configuration properties |
| Package manifest | `pom.xml` (Maven) or `build.gradle.kts` (Gradle) |

**Example: External Configuration**

In webMethods:
```
IS Admin → Settings → Global Variables:
  INVENTORY_SERVICE_URL = http://inventory.local:8081
  ORDER_TIMEOUT = 10000
```

In Spring Boot (`application.yml`):
```yaml
integration:
  inventory-service:
    url: ${INVENTORY_SERVICE_URL:http://localhost:8081}
    timeout-seconds: ${ORDER_TIMEOUT_SECONDS:10}
```

**Key insight:** Environment variables inject into YAML properties with `${}` syntax.

---

### 2. Flow Service → Java Service + Spring Controller

| webMethods | Spring Boot |
|-----------|------------|
| Flow service (mapped endpoint) | Controller method with `@PostMapping`, `@GetMapping`, etc. |
| Input/output document types | DTOs (Data Transfer Objects) with `@Valid` annotations |
| validatePipeline step | Bean Validation (`@NotNull`, `@Size`, `@Email`, etc.) |
| pub.flow:setError / throw | Custom exceptions caught by `@RestControllerAdvice` |

**Example: Order Creation**

webMethods Flow:
```
validatePipeline (with document type constraints)
→ if !allValid: pub.flow:setError
→ else: invoke inventoryService
→ if inventory available: createOrder (JDBC adapter)
→ else: pub.flow:throwExceptionForFault
→ map to output document
```

Spring Boot Java:
```java
@PostMapping
public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody OrderRequest request) {
    // @Valid triggers Bean Validation automatically
    // Exceptions from service calls caught by GlobalExceptionHandler
    OrderResponse response = orderService.createOrder(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}
```

---

### 3. HTTP Adapter / REST API Descriptors → WebClient + Service Class

| webMethods | Spring Boot |
|-----------|------------|
| HTTP adapter invoke (outbound) | `WebClient` (Spring WebFlux) |
| Connection alias configuration | `@Bean` returning `WebClient.builder()` |
| Timeout / retry configuration | `.timeout()`, `.retry()` methods on WebClient |
| Response mapping | Jackson automatic deserialization |

**Example: Calling Inventory Service**

webMethods HTTP Adapter:
```
HTTP Invoke to http://inventory:8081/inventory/validate
Input: { items: [ { productId, quantity }, ... ] }
Output: { allAvailable: true, items: [ ... ] }
```

Spring Boot WebClient (`InventoryClient.java`):
```java
InventoryCheckResponse response = webClient
    .post()
    .uri("/inventory/validate")
    .bodyValue(requestBody)
    .retrieve()
    .bodyToMono(InventoryCheckResponse.class)
    .timeout(Duration.ofSeconds(timeoutSeconds))
    .block();
```

---

### 4. Document Types (IData) → Java POJOs + Lombok

| webMethods | Spring Boot |
|-----------|------------|
| Document Type definition | Java POJO (Plain Old Java Object) |
| Document list manipulation | `List<T>` with stream API |
| Field transformation (map step) | Lambda expressions or helper methods |

**Example: Order Item**

webMethods Document Type:
```
documentType: OrderItem
  productId: String
  productName: String
  quantity: Integer
  unitPrice: Decimal
  lineTotal: Decimal (calculated)
```

Spring Boot Java:
```java
@Data                    // Lombok: generates getters, setters, equals, hashCode, toString
@Builder                 // Lombok: builder pattern
@NoArgsConstructor       // Lombok: no-arg constructor
@AllArgsConstructor      // Lombok: all-arg constructor
public class OrderItem {
    private String productId;
    private String productName;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal lineTotal;

    public void calculateLineTotal() {
        this.lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
```

---

### 5. Global Error Handling → GlobalExceptionHandler

| webMethods | Spring Boot |
|-----------|------------|
| Package-level error handler | `@RestControllerAdvice` class |
| try/catch in every flow | Single handler catches all exceptions |
| Fault documents | `@ExceptionHandler` methods return `ApiError` |

**Example: Order Not Found**

webMethods Flow:
```
Try:
  JDBC query for order
Catch:
  If NO_DATA_FOUND:
    pub.flow:setError ("Order not found", 404)
```

Spring Boot:
```java
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<ApiError> handleOrderNotFound(OrderNotFoundException ex, ...) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiError.of(404, "NOT_FOUND", ex.getMessage(), ...));
    }
}
```

Any `OrderNotFoundException` thrown anywhere in the app is caught here automatically.

---

### 6. Kotlin Features (Inventory Service)

Kotlin is a modern JVM language that's 100% compatible with Java but far more concise. Here are the key advantages:

#### Data Classes (replaces Lombok)
```kotlin
data class Product(
    val productId: String,
    val name: String,
    val category: String,
    val unitPrice: BigDecimal,
    val stockQuantity: Int
)
// Compiler auto-generates: equals, hashCode, toString, copy()
// One line replaces 20+ lines of Java boilerplate
```

#### Null Safety (built into type system)
```kotlin
// Java: Optional<Product> product = catalog.get(id);
// Kotlin:
val product: Product? = catalog[id]  // ? = nullable type
val name = product?.name             // ?. = safe call (returns null if product is null)
val qty = product?.stockQuantity ?: 0  // ?: = Elvis operator (default if null)
```

#### Extension Functions (add methods without inheritance)
```kotlin
fun Product.isLowStock(threshold: Int = 10): Boolean =
    this.stockQuantity in 1..threshold

// Now use it:
val product = ...
if (product.isLowStock()) { /* ... */ }
```

#### Coroutines (lightweight async/concurrency)
```kotlin
suspend fun validateInventory(request: ValidationRequest): InventoryCheckResponse {
    val results = withContext(Dispatchers.IO) {
        request.items.map { item ->
            async { checkSingleItem(item) }
        }.awaitAll()
    }
    // Like pub.flow:invoke with async completion
}
```

#### When expressions (exhaustive switch)
```kotlin
when (orderStatus) {
    OrderStatus.PENDING -> { /* ... */ }
    OrderStatus.SHIPPED -> { /* ... */ }
    else -> { /* ... */ }
}
// Compiler ensures all cases are covered
```

---

## Key Architecture Patterns

### 1. Separation of Concerns

```
Controller (HTTP)  ← Request/Response
    ↓
Service (Business) ← Domain Logic
    ↓
Client (HTTP)      ← Outbound Calls
```

In webMethods, this is:
```
REST Resource Descriptor
    ↓
Flow Service (main logic)
    ↓
HTTP Adapter / JDBC Adapter
```

### 2. Configuration via Environment Variables

Both services read config from environment or `application.yml`:

**Local development:**
```bash
INVENTORY_SERVICE_URL=http://localhost:8081 \
java -jar order-service-1.0.0.jar
```

**Docker deployment:**
```yaml
environment:
  - INVENTORY_SERVICE_URL=http://inventory-service:8081
```

### 3. Health Checks for Service Dependencies

The `docker-compose.yml` includes a `healthcheck` that ensures `inventory-service` is ready before `order-service` starts:

```yaml
order-service:
  depends_on:
    inventory-service:
      condition: service_healthy
```

Like webMethods cluster health monitoring, this ensures services start in the correct order.

---

## How to Run

### Prerequisites

- Docker Desktop (includes Docker Compose)
- OR: Java 17, Maven, Gradle (to run locally without Docker)

### Option 1: Docker Compose (Recommended)

Build and start both services with one command:

```bash
cd /path/to/webmethods-java-kotlin-project
docker-compose up --build
```

This:
1. Builds order-service (Java) Docker image
2. Builds inventory-service (Kotlin) Docker image
3. Starts both containers on the `wm-integration-net` network
4. Waits for health checks to pass

**Output:**
```
order-service     | 2024-03-27 12:00:00 ... o.s.b.w.e.tomcat.TomcatWebServer : Tomcat started on port(s): 8080
inventory-service | 2024-03-27 12:00:00 ... o.s.b.w.e.tomcat.TomcatWebServer : Tomcat started on port(s): 8081
```

**Access endpoints:**
- Order Service: `http://localhost:8080`
- Inventory Service: `http://localhost:8081`

To stop:
```bash
docker-compose down
```

---

### Option 2: Local Development (without Docker)

#### Build and run Order Service (Java):

```bash
cd order-service
mvn clean install
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8080"
```

#### Build and run Inventory Service (Kotlin) [in separate terminal]:

```bash
cd inventory-service
gradle bootRun --args="--server.port=8081"
```

Both services are now running and can communicate.

---

## Testing All Endpoints

### 1. Create an Order

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-001",
    "customerEmail": "john@example.com",
    "items": [
      {
        "productId": "PROD-001",
        "quantity": 5
      },
      {
        "productId": "PROD-002",
        "quantity": 2
      }
    ],
    "shippingAddress": "123 Main St, Springfield, IL",
    "currency": "USD",
    "notes": "Priority order"
  }'
```

**Expected Response (201 Created):**
```json
{
  "orderId": "ORD-ABC12345",
  "customerId": "CUST-001",
  "customerEmail": "john@example.com",
  "items": [
    {
      "productId": "PROD-001",
      "productName": "Industrial Sensor Module",
      "quantity": 5,
      "unitPrice": 149.99,
      "lineTotal": 749.95
    }
  ],
  "status": "PENDING",
  "totalAmount": 2149.85,
  "currency": "USD",
  "shippingAddress": "123 Main St, Springfield, IL",
  "createdAt": "2024-03-27T12:00:00Z",
  "updatedAt": "2024-03-27T12:00:00Z",
  "message": "Order created successfully"
}
```

Note: The order-service calls `POST /inventory/validate` to the inventory-service, which checks stock and returns product prices.

---

### 2. Get a Specific Order

```bash
curl -X GET http://localhost:8080/api/v1/orders/ORD-ABC12345
```

**Expected Response (200 OK):**
```json
{
  "orderId": "ORD-ABC12345",
  "customerId": "CUST-001",
  ...
}
```

---

### 3. List Orders (filtered by customer)

```bash
curl -X GET "http://localhost:8080/api/v1/orders?customerId=CUST-001"
```

Returns a list of all orders for that customer (most recent first).

---

### 4. Update Order Status

```bash
curl -X PUT http://localhost:8080/api/v1/orders/ORD-ABC12345/status \
  -H "Content-Type: application/json" \
  -d '{
    "status": "CONFIRMED",
    "reason": "Payment received"
  }'
```

**Status Transitions (Business Rules):**
```
PENDING → CONFIRMED | CANCELLED
CONFIRMED → PROCESSING | CANCELLED
PROCESSING → SHIPPED | CANCELLED
SHIPPED → DELIVERED
DELIVERED → (none)
CANCELLED → (none)
```

---

### 5. Transform a Document (Legacy to Canonical)

```bash
curl -X POST http://localhost:8080/api/v1/orders/transform \
  -H "Content-Type: application/json" \
  -d '{
    "sourceFormat": "legacy",
    "targetFormat": "canonical",
    "payload": {
      "cust_id": "CUST-001",
      "ord_date": "2024-03-27",
      "prod_list": [
        { "productId": "PROD-001", "qty": 5 }
      ],
      "ship_to": "123 Main St"
    }
  }'
```

**Expected Response:**
```json
{
  "sourceFormat": "legacy",
  "targetFormat": "canonical",
  "transformedPayload": {
    "customerId": "CUST-001",
    "orderDate": "2024-03-27",
    "lineItems": [...],
    "shippingAddress": "123 Main St",
    "_format": "canonical",
    "_version": "1.0",
    "_transformedAt": "2024-03-27T12:00:00Z"
  },
  "appliedTransformations": [
    "Renamed: cust_id → customerId",
    "Renamed: ord_date → orderDate",
    ...
  ],
  "transformedAt": "2024-03-27T12:00:00Z",
  "success": true,
  "message": "Transformation completed successfully"
}
```

---

### 6. Check Inventory Service Health

```bash
curl -X GET http://localhost:8081/inventory/health
```

**Expected Response:**
```json
{
  "status": "UP",
  "service": "inventory-service",
  "language": "Kotlin",
  "version": "1.0.0"
}
```

---

### 7. List Available Products

```bash
curl -X GET http://localhost:8081/inventory
```

Or filtered by category:
```bash
curl -X GET "http://localhost:8081/inventory?category=electronics"
```

---

### 8. Check Low Stock Alerts

```bash
curl -X GET http://localhost:8081/inventory/alerts/low-stock
```

**Sample Response (PROD-003 has low stock, PROD-004 is out):**
```json
[
  {
    "severity": "WARNING",
    "productId": "PROD-003",
    "name": "Data Integration Adapter",
    "stockQuantity": 8,
    "threshold": 10,
    "message": "Low stock — only 8 remaining"
  },
  {
    "severity": "CRITICAL",
    "productId": "PROD-004",
    "name": "Secure Vault Module",
    "stockQuantity": 0,
    "message": "OUT OF STOCK"
  }
]
```

---

### 9. Test Error Handling: Insufficient Inventory

Try creating an order with too many items of a low-stock product:

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-002",
    "customerEmail": "jane@example.com",
    "items": [
      {
        "productId": "PROD-004",  # Out of stock!
        "quantity": 10
      }
    ],
    "shippingAddress": "456 Oak Ave"
  }'
```

**Expected Response (409 Conflict):**
```json
{
  "status": 409,
  "error": "INVENTORY_CONFLICT",
  "message": "Insufficient inventory for product PROD-004: requested 10, available 0",
  "path": "/api/v1/orders",
  "timestamp": "2024-03-27T12:00:00Z"
}
```

---

### 10. Test Validation: Missing Required Fields

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-003"
    # Missing customerEmail, items, shippingAddress!
  }'
```

**Expected Response (400 Bad Request):**
```json
{
  "status": 400,
  "error": "VALIDATION_FAILED",
  "message": "Request validation failed. Check fieldErrors for details.",
  "path": "/api/v1/orders",
  "fieldErrors": [
    {
      "field": "customerEmail",
      "rejectedValue": "null",
      "message": "Customer email is required"
    },
    {
      "field": "items",
      "rejectedValue": "null",
      "message": "Order must contain at least one item"
    }
  ],
  "timestamp": "2024-03-27T12:00:00Z"
}
```

---

## Transitioning from webMethods: Key Tips

### 1. Think in REST Endpoints, Not Web Services

**webMethods way:**
- Web service descriptors map Flow services
- WSDL/SOAP contracts

**Spring Boot way:**
- `@RestController` methods ARE the endpoints
- OpenAPI/Swagger (optional but recommended)
- Simpler: just HTTP verbs (GET, POST, PUT, DELETE) + JSON

### 2. Configuration is External, Not Hard-Coded

**webMethods way:**
```
Hard-code connection URLs in flows
→ Use IS Admin to override (risky!)
```

**Spring Boot way:**
```yaml
# application.yml
integration:
  inventory-service:
    url: ${INVENTORY_SERVICE_URL:http://localhost:8081}
```

Environment variables override defaults. Safe and portable.

### 3. Exceptions are Caught Globally

**webMethods way:**
```
Every flow has try/catch blocks
→ Each service handles its own errors
→ Inconsistent error responses
```

**Spring Boot way:**
```
One @RestControllerAdvice catches ALL exceptions
→ Consistent error format everywhere
→ No repetitive try/catch in every method
```

### 4. Use DTOs to Separate External & Internal Models

**webMethods way:**
- One document type for input/output
- Hard to change without breaking clients

**Spring Boot way:**
```java
OrderRequest  // Inbound DTO (what clients send)
    ↓
Order        // Domain model (internal representation)
    ↓
OrderResponse // Outbound DTO (what clients receive)
```

Change internal logic without breaking the API contract.

### 5. Kotlin Cuts Code in Half

**Java approach (verbose):**
```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Product {
    private String id;
    private String name;
    // ... getters, setters, equals, hashCode, toString — 50+ lines
}
```

**Kotlin approach (concise):**
```kotlin
data class Product(
    val id: String,
    val name: String
)
// Everything auto-generated — 2 lines!
```

### 6. Leverage the Ecosystem

webMethods has IS-specific adapters and built-ins. Spring Boot has the entire Java/JVM ecosystem:
- **Database:** Spring Data JPA (like JDBC adapter, but better)
- **Messaging:** Spring Cloud Stream, Kafka, RabbitMQ (like IS publish/subscribe)
- **Monitoring:** Micrometer, Prometheus (like IS monitoring)
- **Async:** CompletableFuture, Kotlin Coroutines (like IS scheduled tasks)
- **Testing:** JUnit, Mockito, Testcontainers (better than webMethods testing)

---

## Code Walkthrough: Order Creation Flow

Let's trace a complete request from HTTP to inventory check to response.

### Step 1: User Sends Request

```bash
curl -X POST http://localhost:8080/api/v1/orders -d '{ ... }'
```

### Step 2: Spring Deserializes to OrderRequest

```java
// OrderController.java
@PostMapping
public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody OrderRequest request) {
    // Spring automatically:
    // 1. Parses JSON body
    // 2. Validates @NotNull, @Size, etc. annotations
    // 3. If invalid, throws MethodArgumentNotValidException
    //    (caught by GlobalExceptionHandler → HTTP 400)

    OrderResponse response = orderService.createOrder(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}
```

### Step 3: Service Business Logic

```java
// OrderService.java
public OrderResponse createOrder(OrderRequest request) {
    log.info("Creating order for customer: {}", request.getCustomerId());

    // Build preliminary items (without prices yet)
    List<OrderItem> preliminaryItems = request.getItems().stream()
        .map(itemReq -> OrderItem.builder()
            .productId(itemReq.getProductId())
            .quantity(itemReq.getQuantity())
            .build())
        .collect(Collectors.toList());

    // Call inventory service
    InventoryCheckResponse inventoryCheck = inventoryClient.checkInventory(preliminaryItems);

    // Check if all items are available
    if (!inventoryCheck.isAllAvailable()) {
        throw new InventoryException(...);
        // GlobalExceptionHandler catches this → HTTP 409
    }

    // Enrich items with pricing from inventory response
    List<OrderItem> enrichedItems = enrichOrderItems(preliminaryItems, inventoryCheck);

    // Create Order domain object
    Order order = Order.newOrder(
        request.getCustomerId(),
        request.getCustomerEmail(),
        enrichedItems,
        request.getShippingAddress(),
        request.getCurrency()
    );

    // Store (in-memory; production: JPA repository)
    orderStore.put(order.getOrderId(), order);

    return OrderResponse.from(order, "Order created successfully");
}
```

### Step 4: Inventory Check (HTTP Call)

```java
// InventoryClient.java
public InventoryCheckResponse checkInventory(List<OrderItem> items) {
    log.info("Checking inventory for {} items", items.size());

    // Build POST /inventory/validate request
    Map<String, Object> requestBody = new HashMap<>();
    requestBody.put("items", items.stream()
        .map(item -> Map.of(
            "productId", item.getProductId(),
            "quantity", item.getQuantity()
        ))
        .collect(Collectors.toList()));

    // Call inventory service via WebClient
    try {
        InventoryCheckResponse response = webClient
            .post()
            .uri("/inventory/validate")
            .bodyValue(requestBody)
            .retrieve()
            .bodyToMono(InventoryCheckResponse.class)
            .timeout(Duration.ofSeconds(timeoutSeconds))
            .block();  // Block async call (in real app, keep it async)

        log.info("Inventory check complete. All available: {}", response.isAllAvailable());
        return response;
    } catch (Exception e) {
        throw new InventoryException("Could not connect to inventory service: " + e.getMessage());
    }
}
```

### Step 5: Inventory Service Processes Request

```kotlin
// InventoryController.kt
@PostMapping("/validate")
fun validateInventory(@Valid @RequestBody request: ValidationRequest): ResponseEntity<InventoryCheckResponse> {
    val response = runBlocking {
        inventoryService.validateInventory(request)
    }
    return ResponseEntity.ok(response)
}

// InventoryService.kt
suspend fun validateInventory(request: ValidationRequest): InventoryCheckResponse {
    log.info("Validating inventory for ${request.items.size} items")

    // Check each item concurrently
    val availabilityResults = withContext(Dispatchers.IO) {
        request.items.map { item ->
            async { checkSingleItem(item) }
        }.awaitAll()
    }

    val allAvailable = availabilityResults.all { it.available }

    return InventoryCheckResponse(
        allAvailable = allAvailable,
        items = availabilityResults,
        message = if (allAvailable) "All items available" else "Some items unavailable"
    )
}

private fun checkSingleItem(item: ValidationItem): ItemAvailability {
    val product = catalog[item.productId]
        ?: return ItemAvailability(..., available = false, ...)

    return product.toItemAvailability(item.quantity)
        .also { result ->
            log.debug("Item check: ${item.productId} requested=${item.quantity}, available=${product.stockQuantity}")
        }
}
```

The Kotlin extension function `toItemAvailability()` transforms a `Product` into an `ItemAvailability` response.

### Step 6: Response Returns to Order Service

```java
// Back in OrderService.enrichOrderItems()
private List<OrderItem> enrichOrderItems(List<OrderItem> items,
                                          InventoryCheckResponse inventoryCheck) {
    Map<String, InventoryCheckResponse.ItemAvailability> availabilityMap = inventoryCheck
        .getItems().stream()
        .collect(Collectors.toMap(
            InventoryCheckResponse.ItemAvailability::getProductId,
            item -> item
        ));

    return items.stream()
        .map(item -> {
            InventoryCheckResponse.ItemAvailability avail = availabilityMap.get(item.getProductId());
            if (avail != null) {
                item.setProductName(avail.getProductName());
                item.setUnitPrice(avail.getUnitPrice());
                item.calculateLineTotal();
            }
            return item;
        })
        .collect(Collectors.toList());
}
```

### Step 7: Response Serialized to JSON

```java
// OrderResponse converted to JSON
{
  "orderId": "ORD-ABC12345",
  "customerId": "CUST-001",
  "items": [
    {
      "productId": "PROD-001",
      "productName": "Industrial Sensor Module",    // Filled by enrichment!
      "quantity": 5,
      "unitPrice": 149.99,                         // From inventory!
      "lineTotal": 749.95                          // Calculated!
    }
  ],
  "status": "PENDING",
  "totalAmount": 2149.85,
  ...
}
```

Spring's Jackson automatically serializes the Java object to JSON.

---

## Advanced Concepts

### 1. Document Transformation (webMethods EDI feature)

The `POST /api/v1/orders/transform` endpoint demonstrates document mapping — transforming JSON from one format to another.

**Legacy Format (webMethods ERP system):**
```json
{
  "cust_id": "CUST-001",
  "ord_date": "2024-03-27",
  "prod_list": [ ... ],
  "ship_to": "123 Main St"
}
```

**Canonical Format (internal system):**
```json
{
  "customerId": "CUST-001",
  "orderDate": "2024-03-27",
  "lineItems": [ ... ],
  "shippingAddress": "123 Main St",
  "_format": "canonical",
  "_version": "1.0",
  "_transformedAt": "2024-03-27T12:00:00Z"
}
```

In webMethods, you'd use a Transformer or map step to move fields. Here, it's plain Java with `Jackson`'s `JsonNode` API:

```java
private JsonNode transformLegacyToCanonical(JsonNode input, List<String> log) {
    ObjectNode output = objectMapper.createObjectNode();

    if (input.has("cust_id")) {
        output.put("customerId", input.get("cust_id").asText());
        log.add("Renamed: cust_id → customerId");
    }
    // ... more mappings

    return output;
}
```

### 2. Kotlin Sealed Classes (Type-Safe Enums)

The inventory service uses sealed classes for stock alerts:

```kotlin
sealed class StockAlert {
    data class LowStock(val product: Product, val threshold: Int) : StockAlert()
    data class OutOfStock(val product: Product) : StockAlert()
    data class Replenished(val product: Product, val addedQuantity: Int) : StockAlert()
}
```

Pattern matching with `when`:

```kotlin
when (alert) {
    is StockAlert.OutOfStock -> /* Handle out of stock */
    is StockAlert.LowStock -> /* Handle low stock */
    is StockAlert.Replenished -> /* Handle replenishment */
}
```

This is more type-safe than Java enums + switch statements.

### 3. Coroutines for Concurrent Processing

```kotlin
suspend fun validateInventory(request: ValidationRequest): InventoryCheckResponse {
    val availabilityResults = withContext(Dispatchers.IO) {
        request.items.map { item ->
            async { checkSingleItem(item) }  // Start async task
        }.awaitAll()  // Wait for all to complete
    }
    // ...
}
```

In Java, this would require:
```java
List<CompletableFuture<ItemAvailability>> futures = request.getItems().stream()
    .map(item -> CompletableFuture.supplyAsync(() -> checkSingleItem(item)))
    .collect(Collectors.toList());

CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
```

Kotlin is much cleaner!

---

## Production Deployments

### 1. Replace In-Memory Store with Database

Currently, orders are stored in `ConcurrentHashMap` (lost on restart).

**Production approach:**
```java
@Repository
public interface OrderRepository extends JpaRepository<Order, String> {
    List<Order> findByCustomerId(String customerId);
}

@Service
public class OrderService {
    @Autowired
    private OrderRepository orderRepository;

    public OrderResponse createOrder(OrderRequest request) {
        // ...
        orderRepository.save(order);  // Persists to database
    }
}
```

Add `spring-boot-starter-data-jpa` and `spring-boot-starter-postgresql` to `pom.xml`.

### 2. Add API Documentation (OpenAPI/Swagger)

Add dependency:
```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-ui</artifactId>
    <version>1.7.0</version>
</dependency>
```

Access at: `http://localhost:8080/swagger-ui.html`

### 3. Enable HTTPS

```yaml
server:
  ssl:
    key-store: classpath:keystore.jks
    key-store-password: ${KEYSTORE_PASSWORD}
    key-store-type: JKS
```

### 4. Add Message Queues (Kafka, RabbitMQ)

Replace synchronous HTTP calls with async messaging:
```java
@SendTo("orders-topic")
public Order createOrder(OrderRequest request) {
    // ...
    return order;  // Published to Kafka
}
```

Like webMethods publish/subscribe!

### 5. Kubernetes Deployment

Generate Kubernetes manifests from docker-compose:
```bash
kompose convert
```

Or manually create `deployment.yaml` and `service.yaml`.

---

## Troubleshooting

### Service Can't Connect to Inventory Service

**Symptom:**
```
Could not connect to inventory service: Connection refused
```

**Fix:**
- Check `INVENTORY_SERVICE_URL` environment variable
- Ensure inventory-service is running (`docker-compose ps`)
- Check Docker network: `docker network ls` and `docker network inspect wm-integration-net`

### Validation Errors

**Symptom:**
```json
{
  "error": "VALIDATION_FAILED",
  "fieldErrors": [
    {
      "field": "customerEmail",
      "message": "Customer email must be valid"
    }
  ]
}
```

**Fix:** Check the `@Email`, `@NotNull`, `@Size` constraints in the DTO.

### Port Already in Use

**Symptom:**
```
Caused by: java.net.BindException: Address already in use
```

**Fix:**
```bash
lsof -i :8080  # Find what's using port 8080
kill -9 <PID>
```

Or use a different port:
```bash
SERVER_PORT=9090 java -jar order-service.jar
```

### Gradle Build Slow (Kotlin)

Kotlin compilation is slower than Java. Add to `build.gradle.kts`:
```kotlin
tasks.withType<KotlinCompile> {
    kotlinOptions {
        incremental = true
    }
}
```

---

## Summary

This project bridges webMethods and Spring Boot by:

1. **Replacing Flow services** with Java Spring controllers and services
2. **Mapping HTTP adapters** to WebClient calls
3. **Implementing global error handling** instead of per-service try/catch
4. **Using Kotlin** for concise, modern code (like webMethods trying to be modern)
5. **Containerizing** with Docker (like webMethods Docker deployments)
6. **Configuring externally** via environment variables and YAML

The key insight: **webMethods is a platform; Spring Boot is a framework.** Both solve the same problems (REST APIs, service-to-service calls, transformation, error handling), but Spring Boot gives you freedom and flexibility.

Start with this project as a template and extend it:
- Add a database (JPA)
- Add message queues (Kafka)
- Add monitoring (Micrometer)
- Add caching (Redis)
- Deploy to Kubernetes

Good luck!

---

## Running Tests

### Order Service (Java — JUnit 5 + Mockito)

```bash
cd order-service
mvn test
```

Run a specific test class:
```bash
mvn test -Dtest=OrderServiceTest
```

Run with verbose output:
```bash
mvn test -pl order-service --no-transfer-progress
```

### Inventory Service (Kotlin — JUnit 5 + MockK)

```bash
cd inventory-service
./gradlew test
```

Run a specific test class:
```bash
./gradlew test --tests "com.example.inventoryservice.service.InventoryServiceTest"
```

View the HTML test report after a run:
```bash
open inventory-service/build/reports/tests/test/index.html
```

---

### Mockito vs MockK — Why Kotlin Developers Prefer MockK

Both libraries mock objects for unit testing, but they have meaningfully different ergonomics for Kotlin code.

**Mockito** (used in order-service) was built for Java. It relies on runtime bytecode manipulation and requires `open` classes (or the `all-open` compiler plugin) to mock Kotlin classes, because Kotlin classes are `final` by default. Kotlin's null-safety system also clashes with Mockito's `any()` matcher, which returns `null` in a null-unsafe context — requiring `anyOrNull()` or nullable type workarounds.

**MockK** (used in inventory-service) was purpose-built for Kotlin. It understands Kotlin's type system natively, handles `final` classes without configuration, works seamlessly with coroutines via `coEvery`/`coVerify`, and provides Kotlin-idiomatic syntax for stubs and verifications. For example:

```kotlin
// Mockito-Kotlin (needs wrapper library for null-safety):
whenever(service.getProduct(any())).thenReturn(item)

// MockK (native Kotlin, no wrapper needed):
every { service.getProduct(any()) } returns item

// MockK with coroutines (suspend functions):
coEvery { service.validateInventory(any()) } returns response
```

In this project, we use **MockK for pure unit tests** of the Kotlin service layer (`InventoryServiceTest`, `ExtensionsTest`) and **Mockito via `@MockBean`** for the Spring `@WebMvcTest` slice tests (`InventoryControllerTest`), because Spring Boot's test infrastructure injects `@MockBean` instances using Mockito under the hood.

---

### Testing Strategy Overview

The test suite follows a layered strategy that mirrors the application's own layered architecture.

**Unit tests** cover individual classes in isolation. `OrderServiceTest` and `InventoryServiceTest` verify business logic by mocking all collaborators (database, HTTP clients). These tests are fast, deterministic, and run without any network or I/O.

**Controller slice tests** (`OrderControllerTest`, `InventoryControllerTest`) use Spring's `@WebMvcTest` to spin up only the web layer — no full application context, no real service implementations. MockMvc drives HTTP requests through the full request-processing pipeline (deserialization, validation, handler, response serialization) while mocking the service layer. This catches HTTP contract regressions without the cost of a full integration test.

**Exception handler tests** (`GlobalExceptionHandlerTest`) trigger each exception type through the controller layer and assert on the HTTP status code and the structured `ApiError` JSON body. This ensures API consumers always receive a consistent error envelope regardless of the failure mode.

**Extension function tests** (`ExtensionsTest`) treat each extension function as a pure function and test it with boundary values and parameterised inputs. Extension functions are often used as building blocks across the service — isolating them prevents silent regressions when the functions are changed.

Each test class follows the **Arrange → Act → Assert** pattern and uses nested `@DisplayName` classes to group related scenarios, making test output easy to read in CI logs and IDE test runners.
