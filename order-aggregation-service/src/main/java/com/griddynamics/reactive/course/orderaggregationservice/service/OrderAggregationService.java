package com.griddynamics.reactive.course.orderaggregationservice.service;

import com.griddynamics.reactive.course.orderaggregationservice.client.OrderSearchClient;
import com.griddynamics.reactive.course.orderaggregationservice.client.ProductInfoClient;
import com.griddynamics.reactive.course.orderaggregationservice.domain.UserInfo;
import com.griddynamics.reactive.course.orderaggregationservice.model.AggregatedOrder;
import com.griddynamics.reactive.course.orderaggregationservice.model.Order;
import com.griddynamics.reactive.course.orderaggregationservice.model.Product;
import com.griddynamics.reactive.course.orderaggregationservice.repository.UserInfoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Comparator;

/**
 * Core aggregation logic.
 *
 * <p>Pipeline:
 * <ol>
 *   <li>Look up the user in MongoDB by {@code userId}.</li>
 *   <li>Fetch the order stream from the Order Search Service using the user's phone number.</li>
 *   <li>For each order, fetch products from the Product Info Service by product code.</li>
 *   <li>Select the product with the highest score.</li>
 *   <li>Assemble and emit an {@link AggregatedOrder}.</li>
 * </ol>
 *
 * <p>Product enrichment failures are handled gracefully: if the Product Info Service times
 * out or returns an error, the order is still emitted without product data.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderAggregationService {

    private final UserInfoRepository userInfoRepository;
    private final OrderSearchClient orderSearchClient;
    private final ProductInfoClient productInfoClient;

    /**
     * Returns a reactive stream of aggregated orders for the given user.
     *
     * @param userId the user identifier
     * @return {@link Flux} of {@link AggregatedOrder}
     * @throws ResponseStatusException 404 when no user is found
     */
    public Flux<AggregatedOrder> aggregateOrders(String userId) {
        log.info("Starting order aggregation for userId={}", userId);
        return userInfoRepository.findByUserId(userId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found: " + userId)))
                .doOnNext(u -> log.info("Resolved user userName={} phoneNumber={}",
                        u.getUserName(), u.getPhoneNumber()))
                .flatMapMany(user ->
                        orderSearchClient.getOrdersByPhone(user.getPhoneNumber())
                                .flatMap(order -> enrichWithBestProduct(user, order))
                );
    }

    // -------------------------------------------------------------------------
    // Internals
    // -------------------------------------------------------------------------

    private Mono<AggregatedOrder> enrichWithBestProduct(UserInfo user, Order order) {
        return productInfoClient.getProductsByCode(order.getProductCode())
                .reduce((p1, p2) -> p1.getScore() >= p2.getScore() ? p1 : p2)
                .map(best -> toAggregatedOrder(user, order, best))
                .switchIfEmpty(Mono.just(toAggregatedOrderNoProduct(user, order)))
                .doOnNext(ao -> log.debug("Emitting aggregated order orderNumber={} productName={}",
                        ao.getOrderNumber(), ao.getProductName()));
    }

    private AggregatedOrder toAggregatedOrder(UserInfo user, Order order, Product product) {
        return AggregatedOrder.builder()
                .orderNumber(order.getOrderNumber())
                .userName(user.getUserName())
                .phoneNumber(user.getPhoneNumber())
                .productCode(order.getProductCode())
                .productId(product.getProductId())
                .productName(product.getProductName())
                .build();
    }

    private AggregatedOrder toAggregatedOrderNoProduct(UserInfo user, Order order) {
        return AggregatedOrder.builder()
                .orderNumber(order.getOrderNumber())
                .userName(user.getUserName())
                .phoneNumber(user.getPhoneNumber())
                .productCode(order.getProductCode())
                .build();
    }
}
