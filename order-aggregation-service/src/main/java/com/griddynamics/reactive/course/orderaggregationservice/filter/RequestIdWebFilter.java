package com.griddynamics.reactive.course.orderaggregationservice.filter;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Extracts (or generates) a {@code requestId} from the incoming HTTP header and writes it
 * into the Reactor {@link reactor.util.context.Context}.  The {@link MdcContextLifter} then
 * copies it into MDC before every signal so all downstream log statements include it.
 *
 * <p>The same id is echoed back in the response header for client-side correlation.
 */
@Component
@Order(-100)
public class RequestIdWebFilter implements WebFilter {

    public static final String REQUEST_ID_HEADER = "requestId";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String requestId = exchange.getRequest().getHeaders().getFirst(REQUEST_ID_HEADER);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }
        final String finalRequestId = requestId;
        exchange.getResponse().getHeaders().set(REQUEST_ID_HEADER, finalRequestId);
        return chain.filter(exchange)
                .contextWrite(ctx -> ctx.put(REQUEST_ID_HEADER, finalRequestId));
    }
}
