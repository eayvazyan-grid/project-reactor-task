package com.griddynamics.reactive.course.orderaggregationservice;

import com.griddynamics.reactive.course.orderaggregationservice.logging.MdcContextLifter;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Operators;

/**
 * Entry point.  On startup the MDC context lifter hook is registered globally so every
 * Reactor pipeline automatically copies {@code requestId} from the Reactor Context into
 * the SLF4J MDC before processing each signal.
 */
@SpringBootApplication
public class OrderAggregationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderAggregationServiceApplication.class, args);
    }

    @PostConstruct
    public void registerMdcHook() {
        Hooks.onEachOperator(
                MdcContextLifter.MDC_CONTEXT_REACTOR_KEY,
                Operators.lift((scannable, subscriber) -> new MdcContextLifter<>(subscriber)));
    }

    @PreDestroy
    public void deregisterMdcHook() {
        Hooks.resetOnEachOperator(MdcContextLifter.MDC_CONTEXT_REACTOR_KEY);
    }
}
