package com.example.orderservice.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Response DTO for document transformation results.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransformResponse {
    private String sourceFormat;
    private String targetFormat;
    private JsonNode transformedPayload;
    private List<String> appliedTransformations;
    private Instant transformedAt;
    private boolean success;
    private String message;
}
