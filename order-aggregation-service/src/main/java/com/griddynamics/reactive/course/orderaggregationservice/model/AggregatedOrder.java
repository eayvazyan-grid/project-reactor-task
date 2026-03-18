package com.griddynamics.reactive.course.orderaggregationservice.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Final aggregated response element streamed to the API consumer.
 * {@code productName} and {@code productId} are omitted from JSON when null
 * (i.e. when the Product Info Service fails or times out).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AggregatedOrder {
    private String orderNumber;
    private String userName;
    private String phoneNumber;
    private String productCode;
    private String productName;  // null when Product Info Service fails
    private String productId;    // null when Product Info Service fails
}
