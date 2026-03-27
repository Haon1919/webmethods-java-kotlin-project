# Quick Start Guide

## 35-Second Setup (Docker Compose)

```bash
cd webmethods-java-kotlin-project
docker-compose up --build
```

That's it! Both services will start and be ready in ~5 minutes.

## Verify It Works (30 Seconds)

### 1. Create an Order

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-001",
    "customerEmail": "john@example.com",
    "items": [
      {"productId": "PROD-001", "quantity": 5}
    ],
    "shippingAddress": "123 Main St"
  }'
```

You should see an order with `orderId`, product name, and price populated from the inventory service.

### 2. Retrieve That Order

```bash
curl http://localhost:8080/api/v1/orders/ORD-XXXXXXXX
```

(Replace XXXXXXXX with the orderId from step 1)

### 3. List All Orders

```bash
curl http://localhost:8080/api/v1/orders
```

### 4. Check Inventory Service

```bash
curl http://localhost:8081/inventory
```

You should see 6 products with varying stock levels.

### 5. Check Low Stock Alerts

```bash
curl http://localhost:8081/inventory/alerts/low-stock
```

You'll see PROD-003 (low stock) and PROD-004 (out of stock).

## What Just Happened?

1. **Order Service** (Java) received your order request
2. **Order Service** called **Inventory Service** (Kotlin) to check stock
3. **Inventory Service** returned product details and prices
4. **Order Service** enriched the order with that data
5. Both services returned JSON responses

This demonstrates service-to-service communication, validation, and error handling—core integration patterns.

## Next Steps

1. **Read the full README.md** for architecture details
2. **Try the other endpoints** (10+ examples in README section 5)
3. **Study the code** (see README section 6 for walkthrough)
4. **Extend it** (add database, API docs, etc.)

## File Locations

- **Order Service (Java):** `order-service/src/main/java/com/example/orderservice/`
- **Inventory Service (Kotlin):** `inventory-service/src/main/kotlin/com/example/inventoryservice/`
- **Full Documentation:** `README.md` (8,000+ words)

## Troubleshooting

**Ports in use?**
```bash
docker-compose down  # Stop existing containers
```

**Want to see logs?**
```bash
docker-compose logs -f order-service
docker-compose logs -f inventory-service
```

**Want to stop?**
```bash
docker-compose down
```

## 10 Curl Commands to Try

See README.md Section 5 for all test cases with expected responses.

---

**Total time to learning: 5 minutes setup + 10 minutes testing + read the README.**
