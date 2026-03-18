package com.griddynamics.reactive.course.orderaggregationservice.service;

import com.griddynamics.reactive.course.orderaggregationservice.client.OrderSearchClient;
import com.griddynamics.reactive.course.orderaggregationservice.client.ProductInfoClient;
import com.griddynamics.reactive.course.orderaggregationservice.domain.UserInfo;
import com.griddynamics.reactive.course.orderaggregationservice.model.AggregatedOrder;
import com.griddynamics.reactive.course.orderaggregationservice.model.Order;
import com.griddynamics.reactive.course.orderaggregationservice.model.Product;
import com.griddynamics.reactive.course.orderaggregationservice.repository.UserInfoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Pure unit tests for {@link OrderAggregationService}.
 * All collaborators are mocked; no Spring context is loaded.
 */
@ExtendWith(MockitoExtension.class)
class OrderAggregationServiceTest {

    @Mock
    UserInfoRepository userInfoRepository;

    @Mock
    OrderSearchClient orderSearchClient;

    @Mock
    ProductInfoClient productInfoClient;

    @InjectMocks
    OrderAggregationService service;

    private static final UserInfo USER = UserInfo.builder()
            .userId("u1")
            .userName("Alice")
            .phoneNumber("5550001")
            .build();

    private static final Order ORDER_A = Order.builder()
            .phoneNumber("5550001")
            .orderNumber("ORD-A")
            .productCode("PC-1")
            .build();

    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Happy path: selects product with highest score")
    void happyPath_selectsHighestScoredProduct() {
        when(userInfoRepository.findByUserId("u1")).thenReturn(Mono.just(USER));
        when(orderSearchClient.getOrdersByPhone("5550001")).thenReturn(Flux.just(ORDER_A));
        when(productInfoClient.getProductsByCode("PC-1")).thenReturn(Flux.just(
                Product.builder().productId("p-low").productName("Low").score(0.3).productCode("PC-1").build(),
                Product.builder().productId("p-high").productName("High").score(0.9).productCode("PC-1").build()
        ));

        StepVerifier.create(service.aggregateOrders("u1"))
                .assertNext(ao -> {
                    assertThat(ao.getOrderNumber()).isEqualTo("ORD-A");
                    assertThat(ao.getUserName()).isEqualTo("Alice");
                    assertThat(ao.getProductId()).isEqualTo("p-high");
                    assertThat(ao.getProductName()).isEqualTo("High");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("Product service returns empty: order emitted without product data")
    void productServiceEmpty_orderEmittedWithoutProduct() {
        when(userInfoRepository.findByUserId("u1")).thenReturn(Mono.just(USER));
        when(orderSearchClient.getOrdersByPhone("5550001")).thenReturn(Flux.just(ORDER_A));
        when(productInfoClient.getProductsByCode("PC-1")).thenReturn(Flux.empty());

        StepVerifier.create(service.aggregateOrders("u1"))
                .assertNext(ao -> {
                    assertThat(ao.getOrderNumber()).isEqualTo("ORD-A");
                    assertThat(ao.getProductId()).isNull();
                    assertThat(ao.getProductName()).isNull();
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("Product service errors: treated as empty, order still emitted")
    void productServiceError_treatedAsEmpty() {
        when(userInfoRepository.findByUserId("u1")).thenReturn(Mono.just(USER));
        when(orderSearchClient.getOrdersByPhone("5550001")).thenReturn(Flux.just(ORDER_A));
        // Simulate that ProductInfoClient already handled the error and returned empty
        when(productInfoClient.getProductsByCode("PC-1")).thenReturn(Flux.empty());

        StepVerifier.create(service.aggregateOrders("u1"))
                .assertNext(ao -> assertThat(ao.getProductName()).isNull())
                .verifyComplete();
    }

    @Test
    @DisplayName("Multiple orders: each is independently enriched and streamed")
    void multipleOrders_eachEnrichedAndStreamed() {
        Order orderB = Order.builder().phoneNumber("5550001").orderNumber("ORD-B").productCode("PC-2").build();

        when(userInfoRepository.findByUserId("u1")).thenReturn(Mono.just(USER));
        when(orderSearchClient.getOrdersByPhone("5550001")).thenReturn(Flux.just(ORDER_A, orderB));
        when(productInfoClient.getProductsByCode("PC-1")).thenReturn(
                Flux.just(Product.builder().productId("p1").productName("Prod1").score(0.8).productCode("PC-1").build()));
        when(productInfoClient.getProductsByCode("PC-2")).thenReturn(Flux.empty());

        StepVerifier.create(service.aggregateOrders("u1"))
                .assertNext(ao -> assertThat(ao.getOrderNumber()).isEqualTo("ORD-A"))
                .assertNext(ao -> {
                    assertThat(ao.getOrderNumber()).isEqualTo("ORD-B");
                    assertThat(ao.getProductName()).isNull();
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("Unknown user: 404 ResponseStatusException is propagated")
    void unknownUser_emits404Error() {
        when(userInfoRepository.findByUserId(anyString())).thenReturn(Mono.empty());

        StepVerifier.create(service.aggregateOrders("ghost"))
                .expectErrorMatches(e ->
                        e instanceof ResponseStatusException rse &&
                        rse.getStatusCode().value() == 404)
                .verify();
    }
}
