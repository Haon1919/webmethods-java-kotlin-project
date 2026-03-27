package com.example.inventoryservice.exception

import com.example.inventoryservice.model.ApiError
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * Global exception handler — same pattern as the Java version, but in Kotlin.
 *
 * Notice how much shorter the Kotlin version is:
 * - No 'public' keyword (Kotlin defaults to public)
 * - No semicolons
 * - More concise ResponseEntity construction
 * - String templates instead of String.format()
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    private val log = LoggerFactory.getLogger(GlobalExceptionHandler::class.java)

    @ExceptionHandler(NoSuchElementException::class)
    fun handleNotFound(ex: NoSuchElementException, request: HttpServletRequest): ResponseEntity<ApiError> {
        log.warn("Resource not found: ${ex.message}")
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
            ApiError(
                status = HttpStatus.NOT_FOUND.value(),
                error = "NOT_FOUND",
                message = ex.message ?: "Resource not found"
            )
        )
    }

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleBadRequest(ex: IllegalArgumentException, request: HttpServletRequest): ResponseEntity<ApiError> {
        log.warn("Bad request: ${ex.message}")
        return ResponseEntity.badRequest().body(
            ApiError(
                status = HttpStatus.BAD_REQUEST.value(),
                error = "BAD_REQUEST",
                message = ex.message ?: "Invalid request"
            )
        )
    }

    @ExceptionHandler(Exception::class)
    fun handleGeneric(ex: Exception, request: HttpServletRequest): ResponseEntity<ApiError> {
        log.error("Unexpected error: ${ex.message}", ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
            ApiError(
                status = HttpStatus.INTERNAL_SERVER_ERROR.value(),
                error = "INTERNAL_ERROR",
                message = "An unexpected error occurred"
            )
        )
    }
}
