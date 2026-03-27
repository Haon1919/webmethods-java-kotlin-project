package com.example.orderservice.dto;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * Request DTO for the document transformation endpoint.
 *
 * This simulates webMethods' document transformation capabilities —
 * where you map fields from one document structure to another.
 * Jackson's @JsonAnySetter allows us to accept arbitrary fields,
 * similar to how webMethods IData can hold any key-value pairs.
 */
@Data
public class TransformRequest {

    @NotBlank(message = "Source format is required (e.g., 'legacy', 'flat', 'erp')")
    private String sourceFormat;

    @NotBlank(message = "Target format is required (e.g., 'canonical', 'enriched')")
    private String targetFormat;

    @NotNull(message = "Payload is required")
    private JsonNode payload;

    private Map<String, String> mappingHints = new HashMap<>();
}
