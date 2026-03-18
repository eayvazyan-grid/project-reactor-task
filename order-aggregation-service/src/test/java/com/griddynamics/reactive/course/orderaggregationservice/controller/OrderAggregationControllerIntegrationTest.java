package com.griddynamics.reactive.course.orderaggregationservice.controller;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.griddynamics.reactive.course.orderaggregationservice.domain.UserInfo;
import com.griddynamics.reactive.course.orderaggregationservice.model.AggregatedOrder;
import com.griddynamics.reactive.course.orderaggregationservice.repository.UserInfoRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.test.StepVerifier;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full-stack integration tests for the order aggregation endpoint.
 *
 * <p>Two WireMock servers stand in for the Order Search Service and the
 * Product Info Service.  An embedded MongoDB (Flapdoodle) is started
 * automatically by the {@code de.flapdoodle.embed.mongo.spring3x} dependency.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class OrderAggregationControllerIntegrationTest {

    // -------------------------------------------------------------------------
    // WireMock servers (shared across all tests in this class)
    // -------------------------------------------------------------------------

    static WireMockServer orderSearchServer;
    static WireMockServer productInfoServer;

    @BeforeAll
    static void startWireMockServers() {
        orderSearchServer = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        productInfoServer = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        orderSearchServer.start();
        productInfoServer.start();
    }

    @AfterAll
    static void stopWireMockServers() {
        orderSearchServer.stop();
        productInfoServer.stop();
    }

    /** Override application properties so WebClients point at the WireMock ports. */
    @DynamicPropertySource
    static void wiremockProperties(DynamicPropertyRegistry registry) {
        registry.add("app.order-search-service.base-url",
                () -> "http://localhost:" + orderSearchServer.port());
        registry.add("app.product-info-service.base-url",
                () -> "http://localhost:" + productInfoServer.port());
    }

    // -------------------------------------------------------------------------
    // Spring beans
    // -------------------------------------------------------------------------

    @Autowired
    WebTestClient webTestClient;

    @Autowired
    UserInfoRepository userInfoRepository;

    // -------------------------------------------------------------------------
    // Test fixtures
    // -------------------------------------------------------------------------

    private static final String USER_ID    = "user-001";
    private static final String PHONE      = "1234567890";
    private static final String ORDER_NUM  = "ORD-001";
    private static final String PROD_CODE  = "PROD-A";

    @BeforeEach
    void seedMongo() {
        userInfoRepository.save(UserInfo.builder()
                .userId(USER_ID)
                .userName("Alice")
                .phoneNumber(PHONE)
                .build()).block();
    }

    @AfterEach
    void cleanMongo() {
        userInfoRepository.deleteAll().block();
        orderSearchServer.resetAll();
        productInfoServer.resetAll();
    }

    // -------------------------------------------------------------------------
    // Tests
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Happy path: orders are enriched with the highest-score product")
    void shouldAggregateOrdersWithProducts() {
        // Stub Order Search Service
        orderSearchServer.stubFor(get(urlPathEqualTo("/orderSearchService/order/phone"))
                .withQueryParam("phoneNumber", equalTo(PHONE))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/x-ndjson")
                        .withBody(
                                "{\"phoneNumber\":\"" + PHONE + "\",\"orderNumber\":\"" + ORDER_NUM + "\",\"productCode\":\"" + PROD_CODE + "\"}\n"
                        )));

        // Stub Product Info Service — two products, second has higher score
        productInfoServer.stubFor(get(urlPathEqualTo("/productInfoService/product/names"))
                .withQueryParam("productCode", equalTo(PROD_CODE))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("[" +
                                "{\"productId\":\"p1\",\"productCode\":\"" + PROD_CODE + "\",\"productName\":\"Product Low\",\"score\":0.4}," +
                                "{\"productId\":\"p2\",\"productCode\":\"" + PROD_CODE + "\",\"productName\":\"Product High\",\"score\":0.9}" +
                                "]")));

        List<AggregatedOrder> results = webTestClient.get()
                .uri("/orders/{userId}", USER_ID)
                .header("requestId", "test-req-001")
                .accept(MediaType.APPLICATION_NDJSON)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_NDJSON)
                .returnResult(AggregatedOrder.class)
                .getResponseBody()
                .collectList()
                .block();

        assertThat(results).hasSize(1);
        AggregatedOrder order = results.get(0);
        assertThat(order.getOrderNumber()).isEqualTo(ORDER_NUM);
        assertThat(order.getUserName()).isEqualTo("Alice");
        assertThat(order.getPhoneNumber()).isEqualTo(PHONE);
        assertThat(order.getProductCode()).isEqualTo(PROD_CODE);
        assertThat(order.getProductName()).isEqualTo("Product High");  // highest score wins
        assertThat(order.getProductId()).isEqualTo("p2");
    }

    @Test
    @DisplayName("Product Info Service timeout: order is still returned without product data")
    void shouldReturnOrderWithoutProductOnTimeout() {
        orderSearchServer.stubFor(get(urlPathEqualTo("/orderSearchService/order/phone"))
                .withQueryParam("phoneNumber", equalTo(PHONE))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/x-ndjson")
                        .withBody("{\"phoneNumber\":\"" + PHONE + "\",\"orderNumber\":\"" + ORDER_NUM + "\",\"productCode\":\"" + PROD_CODE + "\"}\n")));

        // Delay is 4s > timeout-seconds:2 configured in application-test.yml
        productInfoServer.stubFor(get(urlPathEqualTo("/productInfoService/product/names"))
                .withQueryParam("productCode", equalTo(PROD_CODE))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withFixedDelay(4_000)
                        .withHeader("Content-Type", "application/json")
                        .withBody("[]")));

        List<AggregatedOrder> results = webTestClient.get()
                .uri("/orders/{userId}", USER_ID)
                .header("requestId", "test-req-timeout")
                .accept(MediaType.APPLICATION_NDJSON)
                .exchange()
                .expectStatus().isOk()
                .returnResult(AggregatedOrder.class)
                .getResponseBody()
                .collectList()
                .block();

        assertThat(results).hasSize(1);
        AggregatedOrder order = results.get(0);
        assertThat(order.getOrderNumber()).isEqualTo(ORDER_NUM);
        assertThat(order.getProductName()).isNull();   // no product data
        assertThat(order.getProductId()).isNull();
    }

    @Test
    @DisplayName("Product Info Service returns 503: order is still returned without product data")
    void shouldReturnOrderWithoutProductOnServiceUnavailable() {
        orderSearchServer.stubFor(get(urlPathEqualTo("/orderSearchService/order/phone"))
                .withQueryParam("phoneNumber", equalTo(PHONE))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/x-ndjson")
                        .withBody("{\"phoneNumber\":\"" + PHONE + "\",\"orderNumber\":\"" + ORDER_NUM + "\",\"productCode\":\"" + PROD_CODE + "\"}\n")));

        productInfoServer.stubFor(get(urlPathEqualTo("/productInfoService/product/names"))
                .withQueryParam("productCode", equalTo(PROD_CODE))
                .willReturn(aResponse().withStatus(503)));

        List<AggregatedOrder> results = webTestClient.get()
                .uri("/orders/{userId}", USER_ID)
                .header("requestId", "test-req-503")
                .accept(MediaType.APPLICATION_NDJSON)
                .exchange()
                .expectStatus().isOk()
                .returnResult(AggregatedOrder.class)
                .getResponseBody()
                .collectList()
                .block();

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getProductName()).isNull();
    }

    @Test
    @DisplayName("Unknown user returns 404")
    void shouldReturn404ForUnknownUser() {
        webTestClient.get()
                .uri("/orders/unknown-user")
                .header("requestId", "test-req-404")
                .accept(MediaType.APPLICATION_NDJSON)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    @DisplayName("Response is streamed: StepVerifier verifies each element individually")
    void shouldStreamOrdersAsNdjson() {
        orderSearchServer.stubFor(get(urlPathEqualTo("/orderSearchService/order/phone"))
                .withQueryParam("phoneNumber", equalTo(PHONE))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/x-ndjson")
                        .withBody(
                                "{\"phoneNumber\":\"" + PHONE + "\",\"orderNumber\":\"ORD-001\",\"productCode\":\"PROD-A\"}\n" +
                                "{\"phoneNumber\":\"" + PHONE + "\",\"orderNumber\":\"ORD-002\",\"productCode\":\"PROD-B\"}\n"
                        )));

        productInfoServer.stubFor(get(urlPathEqualTo("/productInfoService/product/names"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("[]")));  // empty product list for simplicity

        StepVerifier.create(
                webTestClient.get()
                        .uri("/orders/{userId}", USER_ID)
                        .header("requestId", "test-req-stream")
                        .accept(MediaType.APPLICATION_NDJSON)
                        .exchange()
                        .expectStatus().isOk()
                        .returnResult(AggregatedOrder.class)
                        .getResponseBody()
        )
                .expectNextMatches(o -> "ORD-001".equals(o.getOrderNumber()))
                .expectNextMatches(o -> "ORD-002".equals(o.getOrderNumber()))
                .verifyComplete();
    }
}
