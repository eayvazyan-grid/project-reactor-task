package com.griddynamics.reactive.course.orderaggregationservice.client;

import com.griddynamics.reactive.course.orderaggregationservice.model.Order;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

/**
 * Reactive client for the Order Search Service.
 *
 * <p>The downstream endpoint returns an NDJSON stream, so we decode it with
 * {@code bodyToFlux} which processes each newline-delimited JSON object lazily
 * as it arrives — no buffering of the full response.
 */
@Slf4j
@Component
public class OrderSearchClient {

    private final WebClient webClient;

    public OrderSearchClient(@Qualifier("orderSearchWebClient") WebClient webClient) {
        this.webClient = webClient;
    }

    /**
     * Fetches a reactive stream of orders for the given phone number.
     *
     * @param phoneNumber the phone number to search orders for
     * @return {@link Flux} of {@link Order}, potentially empty
     */
    public Flux<Order> getOrdersByPhone(String phoneNumber) {
        log.debug("Fetching orders for phoneNumber={}", phoneNumber);
        return webClient.get()
                .uri(uri -> uri
                        .path("/orderSearchService/order/phone")
                        .queryParam("phoneNumber", phoneNumber)
                        .build())
                .accept(MediaType.APPLICATION_NDJSON)
                .retrieve()
                .bodyToFlux(Order.class)
                .doOnNext(o -> log.debug("Received order orderNumber={} productCode={}",
                        o.getOrderNumber(), o.getProductCode()))
                .doOnError(e -> log.error("Error fetching orders for phoneNumber={}: {}",
                        phoneNumber, e.getMessage()));
    }
}
