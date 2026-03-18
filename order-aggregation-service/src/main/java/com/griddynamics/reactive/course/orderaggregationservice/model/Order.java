package com.griddynamics.reactive.course.orderaggregationservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a single order element streamed by the Order Search Service (NDJSON).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    private String phoneNumber;
    private String orderNumber;
    private String productCode;
}
