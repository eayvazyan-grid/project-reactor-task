package com.griddynamics.reactive.course.orderaggregationservice.controller;

import com.griddynamics.reactive.course.orderaggregationservice.model.AggregatedOrder;
import com.griddynamics.reactive.course.orderaggregationservice.service.OrderAggregationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * REST endpoint that streams aggregated orders for a given user.
 *
 * <p>The response is produced as {@code application/x-ndjson} so the client
 * receives each {@link AggregatedOrder} as soon as it is assembled, without
 * waiting for all orders to be processed.
 *
 * <p>The {@code requestId} header is handled by {@link
 * com.griddynamics.reactive.course.orderaggregationservice.filter.RequestIdWebFilter}
 * and is available to all log statements via MDC throughout the pipeline.
 */
@Slf4j
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderAggregationController {

    private final OrderAggregationService orderAggregationService;

    @GetMapping(value = "/{userId}", produces = MediaType.APPLICATION_NDJSON_VALUE)
    public Flux<AggregatedOrder> getOrders(@PathVariable String userId) {
        log.info("GET /orders/{} received", userId);
        return orderAggregationService.aggregateOrders(userId);
    }
}
