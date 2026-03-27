package com.example.orderservice.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Global exception handler — equivalent to webMethods' try/catch flow steps
 * at a global/package level, or IS error handling services.
 *
 * @RestControllerAdvice intercepts exceptions thrown by ANY controller and
 * transforms them into structured HTTP error responses. This is the
 * centralized fault handling pattern for Spring Boot services.
 *
 * In webMethods: you might have a global error handler service mapped in
 * your package's error handling configuration. Same concept here.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Handles order-not-found — maps to HTTP 404.
     * Like webMethods' documentNotFound fault pattern.
     */
    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<ApiError> handleOrderNotFound(
            OrderNotFoundException ex, HttpServletRequest request) {
        log.warn("Order not found: {}", ex.getOrderId());
        ApiError error = ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                "NOT_FOUND",
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    /**
     * Handles inventory failures — maps to HTTP 409 Conflict.
     * Like a webMethods adapter fault for insufficient stock.
     */
    @ExceptionHandler(InventoryException.class)
    public ResponseEntity<ApiError> handleInventoryException(
            InventoryException ex, HttpServletRequest request) {
        log.warn("Inventory check failed: {}", ex.getMessage());
        ApiError error = ApiError.of(
                HttpStatus.CONFLICT.value(),
                "INVENTORY_CONFLICT",
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    /**
     * Handles Bean Validation failures (@NotNull, @Size, etc.) — HTTP 400.
     * Equivalent to webMethods validatePipeline throwing a validation error.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationErrors(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        BindingResult bindingResult = ex.getBindingResult();

        List<ApiError.FieldError> fieldErrors = bindingResult.getFieldErrors().stream()
                .map(fe -> new ApiError.FieldError(
                        fe.getField(),
                        fe.getRejectedValue() != null ? fe.getRejectedValue().toString() : "null",
                        fe.getDefaultMessage()
                ))
                .collect(Collectors.toList());

        log.warn("Validation failed for {} fields", fieldErrors.size());

        ApiError error = ApiError.builder()
                .status(HttpStatus.BAD_REQUEST.value())
                .error("VALIDATION_FAILED")
                .message("Request validation failed. Check fieldErrors for details.")
                .path(request.getRequestURI())
                .fieldErrors(fieldErrors)
                .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    /**
     * Handles downstream service errors (WebClient calls to inventory-service).
     * Like webMethods HTTP adapter fault handling.
     */
    @ExceptionHandler(WebClientResponseException.class)
    public ResponseEntity<ApiError> handleWebClientError(
            WebClientResponseException ex, HttpServletRequest request) {
        log.error("Downstream service error: {} {}", ex.getStatusCode(), ex.getMessage());
        ApiError error = ApiError.of(
                HttpStatus.BAD_GATEWAY.value(),
                "DOWNSTREAM_ERROR",
                "Downstream service returned an error: " + ex.getStatusCode(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
    }

    /**
     * Handles illegal state / business rule violations — HTTP 422.
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiError> handleIllegalState(
            IllegalStateException ex, HttpServletRequest request) {
        log.warn("Business rule violation: {}", ex.getMessage());
        ApiError error = ApiError.of(
                HttpStatus.UNPROCESSABLE_ENTITY.value(),
                "BUSINESS_RULE_VIOLATION",
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(error);
    }

    /**
     * Catch-all handler — always have one. Like webMethods' final catch block
     * that logs unexpected errors and returns a generic fault.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGenericException(
            Exception ex, HttpServletRequest request) {
        log.error("Unexpected error at {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        ApiError error = ApiError.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "INTERNAL_ERROR",
                "An unexpected error occurred. Please contact support.",
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }
}
