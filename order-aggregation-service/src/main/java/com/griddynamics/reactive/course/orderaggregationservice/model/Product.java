package com.griddynamics.reactive.course.orderaggregationservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a single product returned by the Product Info Service (JSON array).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Product {
    private String productId;
    private String productCode;
    private String productName;
    private double score;
}
