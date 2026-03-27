package com.example.inventoryservice

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Kotlin Spring Boot entry point.
 *
 * Compare to Java:
 *   Java:   public static void main(String[] args) { SpringApplication.run(...) }
 *   Kotlin: just runApplication<InventoryServiceApplication>(*args)
 *
 * The 'runApplication' is a Kotlin extension function provided by Spring Boot
 * that wraps SpringApplication.run() with Kotlin idioms.
 */
@SpringBootApplication
class InventoryServiceApplication

fun main(args: Array<String>) {
    runApplication<InventoryServiceApplication>(*args)
}
