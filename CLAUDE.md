# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

---

## Project Overview

Educational capstone project demonstrating reactive programming with Spring WebFlux / Project Reactor. Three independent Spring Boot microservices plus MongoDB, all orchestrated via Docker Compose.

| Service | Port | Tech | Role |
|---|---|---|---|
| `order-search-service` | 8081 | Spring Boot 2.4 / Java 11 / WebFlux | Streams orders by phone number (NDJSON) |
| `product-info-service` | 8082 | Spring Boot 2.4 / Java 11 / WebFlux | Returns products by code (blocking `Thread.sleep`, intentional) |
| `order-aggregation-service` | 8083 | Spring Boot 3.2 / Java 17 / WebFlux + Reactive MongoDB | Calls the other two services, enriches with MongoDB user data, streams result |

MongoDB runs on port 27017. Seed data is in `mongo/data/users.json` and is loaded via the `mongoimport` Docker Compose service.

---

## Build & Run Commands

Each service is a standalone Gradle project. Run all commands from within the service directory.

### Build
```bash
cd order-search-service   && ./gradlew build
cd product-info-service   && ./gradlew build
cd order-aggregation-service && ./gradlew build
```

### Run tests only
```bash
./gradlew test
```

### Run a single test class
```bash
./gradlew test --tests "com.griddynamics.reactive.course.orderaggregationservice.service.OrderAggregationServiceTest"
```

### Run a single test method
```bash
./gradlew test --tests "*.OrderAggregationServiceTest.happyPath_selectsHighestScoredProduct"
```

### Run everything via Docker Compose (from repo root)
```bash
docker-compose up --build
```

Stop/start the product-info-service to simulate failure scenarios:
```bash
docker-compose stop product-info-service
docker-compose start product-info-service
```

### Example API call
```bash
curl -N -H "requestId: my-trace-id" \
     -H "Accept: application/x-ndjson" \
     http://localhost:8083/orders/{userId}
```

---

## Architecture — order-aggregation-service (capstone)

This is the most complex service. Its reactive pipeline:

```
GET /orders/{userId}
  → UserInfoRepository.findByUserId()          Mono<UserInfo>   [MongoDB]
  → OrderSearchClient.getOrdersByPhone()       Flux<Order>      [HTTP NDJSON]
    → ProductInfoClient.getProductsByCode()    Flux<Product>    [HTTP JSON, timeout 5s]
      → reduce() → highest score product
      → switchIfEmpty() → emit without product if service fails
  → stream AggregatedOrder elements as NDJSON
```

**MDC / requestId propagation** — the standard ThreadLocal MDC does not work across Reactor thread switches. The solution used here:
1. `RequestIdWebFilter` extracts/generates `requestId` from the request header and stores it in the **Reactor Context** via `contextWrite()`.
2. `MdcContextLifter<T>` (implements `CoreSubscriber<T>`) is registered globally in `OrderAggregationServiceApplication` via `Hooks.onEachOperator`. It copies `requestId` from the Reactor Context into MDC before each signal (`onSubscribe`, `onNext`, `onError`, `onComplete`).
3. `logback-spring.xml` includes `%X{requestId:-N/A}` in the pattern.

**WebClient beans** — two separate `WebClient` beans are defined in `WebClientConfig`, qualified as `orderSearchWebClient` and `productInfoWebClient`. Client classes receive them via explicit constructors with `@Qualifier` (not `@RequiredArgsConstructor`, which doesn't support `@Qualifier`).

**Error / timeout handling** — `ProductInfoClient` applies `.timeout(Duration)` then `.onErrorResume(e -> Flux.empty())`. The service layer uses `.switchIfEmpty()` to produce an `AggregatedOrder` without product fields when the client returns empty.

---

## Testing Conventions

### order-aggregation-service
- **Unit tests** (`OrderAggregationServiceTest`): `@ExtendWith(MockitoExtension.class)` + Mockito mocks + `StepVerifier`. No Spring context.
- **Integration tests** (`OrderAggregationControllerIntegrationTest`): `@SpringBootTest` + two `WireMockServer` instances (standalone, dynamic ports) + Flapdoodle embedded MongoDB. WireMock ports are injected via `@DynamicPropertySource`.
- Test profile `application-test.yml` sets `timeout-seconds: 2`; WireMock timeout stubs use `withFixedDelay(4000)` (> 2s) to trigger the timeout path.
- WireMock 3.x requires Jetty 11 pinned explicitly in `build.gradle` due to a version conflict with Spring Boot 3.2's dependency management BOM.

### order-search-service
- Uses `WebTestClient` + `StepVerifier` with `@SpringBootTest` + `@AutoConfigureWebTestClient`.
- Tests use JUnit 5 (`org.junit.jupiter.api.Test`). Do not add JUnit 4 `@RunWith` — the build uses `useJUnitPlatform()`.

---

## Key Design Contrasts (Educational)

| | `order-search-service` | `product-info-service` |
|---|---|---|
| Delay | `delayElements()` — non-blocking | `Thread.sleep()` — **blocking** (intentional teaching contrast) |
| Response | `Flux<Order>` streamed as NDJSON | `List<Product>` returned as JSON array |
| Purpose | Demonstrates reactive back-pressure | Demonstrates why blocking is problematic |
