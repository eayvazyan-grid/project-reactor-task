package com.griddynamics.reactive.course.orderaggregationservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Configures a dedicated {@link WebClient} bean for each downstream service.
 * Base URLs are externalised via {@code application.yml} so they can be overridden
 * in tests with {@code @DynamicPropertySource}.
 */
@Configuration
public class WebClientConfig {

    @Bean("orderSearchWebClient")
    public WebClient orderSearchWebClient(
            WebClient.Builder builder,
            @Value("${app.order-search-service.base-url}") String baseUrl) {
        return builder.baseUrl(baseUrl).build();
    }

    @Bean("productInfoWebClient")
    public WebClient productInfoWebClient(
            WebClient.Builder builder,
            @Value("${app.product-info-service.base-url}") String baseUrl) {
        return builder.baseUrl(baseUrl).build();
    }
}
