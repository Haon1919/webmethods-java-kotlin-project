package com.example.orderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Main entry point for the Order Service.
 *
 * webMethods equivalent: This is like your Integration Server package startup.
 * In webMethods, your services live in a package; here, the whole application
 * IS the package — deployed as a self-contained Spring Boot fat JAR.
 */
@SpringBootApplication
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
