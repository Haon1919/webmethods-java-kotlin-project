package com.example.orderservice.dto;

import com.example.orderservice.model.OrderItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Inbound DTO for creating an order.
 *
 * In webMethods, inbound document validation is done via Document Type constraints
 * or validatePipeline services. Here, Bean Validation annotations (@NotNull, @Size, etc.)
 * handle this automatically — Spring throws a MethodArgumentNotValidException
 * if validation fails, which our GlobalExceptionHandler catches.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderRequest {

    @NotBlank(message = "Customer ID is required")
    private String customerId;

    @NotBlank(message = "Customer email is required")
    @Email(message = "Customer email must be valid")
    private String customerEmail;

    @NotEmpty(message = "Order must contain at least one item")
    @Size(max = 50, message = "Order cannot exceed 50 items")
    @Valid
    private List<OrderItemRequest> items;

    @NotBlank(message = "Shipping address is required")
    private String shippingAddress;

    private String currency;
    private String notes;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemRequest {
        @NotBlank(message = "Product ID is required")
        private String productId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 999, message = "Quantity cannot exceed 999")
        private Integer quantity;
    }
}
