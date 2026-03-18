package com.griddynamics.reactive.course.orderaggregationservice.client;

import com.griddynamics.reactive.course.orderaggregationservice.model.Product;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;

/**
 * Client for the Product Info Service.
 *
 * <p>This service is known to be slow and unstable.  A configurable timeout is applied,
 * and any error (including {@link java.util.concurrent.TimeoutException}) is caught and
 * turned into an empty stream so the aggregation pipeline can continue without product data.
 */
@Slf4j
@Component
public class ProductInfoClient {

    private final WebClient webClient;
    private final Duration timeout;

    public ProductInfoClient(
            @Qualifier("productInfoWebClient") WebClient webClient,
            @Value("${app.product-info-service.timeout-seconds:5}") long timeoutSeconds) {
        this.webClient = webClient;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
    }

    /**
     * Returns products for the given product code.
     * Falls back to an empty {@link Flux} on any error or timeout.
     *
     * @param productCode the product code to look up
     * @return {@link Flux} of {@link Product}, empty on failure
     */
    public Flux<Product> getProductsByCode(String productCode) {
        log.debug("Fetching products for productCode={}", productCode);
        return webClient.get()
                .uri(uri -> uri
                        .path("/productInfoService/product/names")
                        .queryParam("productCode", productCode)
                        .build())
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<List<Product>>() {})
                .flatMapMany(Flux::fromIterable)
                .timeout(timeout)
                .doOnNext(p -> log.debug("Received product productName={} score={}",
                        p.getProductName(), p.getScore()))
                .onErrorResume(e -> {
                    log.warn("Product info service failed for productCode={}: {}",
                            productCode, e.getMessage());
                    return Flux.empty();
                });
    }
}
