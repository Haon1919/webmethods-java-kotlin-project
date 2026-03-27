package com.example.orderservice.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Application configuration — equivalent to webMethods server configuration
 * and connection aliases defined in Integration Server settings.
 *
 * In webMethods, you'd configure HTTP connections via IS Admin → Settings → Ports
 * or connection aliases. Here, we configure beans that are injected throughout
 * the application via Spring's dependency injection.
 */
@Configuration
public class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    @Value("${integration.inventory-service.url}")
    private String inventoryServiceUrl;

    @Value("${integration.inventory-service.timeout-seconds:10}")
    private int timeoutSeconds;

    /**
     * WebClient is the modern async HTTP client for service-to-service calls.
     * Think of this like webMethods' HTTP connection aliases — configured once,
     * injected everywhere you need to make outbound calls.
     */
    @Bean
    public WebClient inventoryWebClient() {
        return WebClient.builder()
                .baseUrl(inventoryServiceUrl)
                .filter(logRequest())
                .filter(logResponse())
                .build();
    }

    /**
     * Request logging filter — like audit logging in webMethods.
     * Every outbound HTTP call is logged for traceability.
     */
    private ExchangeFilterFunction logRequest() {
        return ExchangeFilterFunction.ofRequestProcessor(request -> {
            log.debug("→ Outbound call: {} {}", request.method(), request.url());
            return Mono.just(request);
        });
    }

    private ExchangeFilterFunction logResponse() {
        return ExchangeFilterFunction.ofResponseProcessor(response -> {
            log.debug("← Response status: {}", response.statusCode());
            return Mono.just(response);
        });
    }
}
