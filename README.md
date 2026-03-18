# Reactive Paradigm — Capstone Project

Educational project demonstrating reactive programming with Spring WebFlux / Project Reactor.
Three independent microservices communicate reactively, with MongoDB as the data store.

| Service | Port | Description |
|---|---|---|
| `order-search-service` | 8081 | Streams orders by phone number (NDJSON) |
| `product-info-service` | 8082 | Returns product info by code (JSON) |
| `order-aggregation-service` | 8083 | Aggregates data from both services + MongoDB and streams the result |

MongoDB is available on port **27017** (`root` / `pwd`).

---

### Prerequisites

- [Docker](https://docs.docker.com/desktop/mac/install/) and [Docker Compose](https://docs.docker.com/compose/install/)
- **Java 17 or higher** (required to build services locally)

---

### Running with Docker Compose

1. Go to the project root directory:
    ```bash
    cd {PROJECT_DIR}
    ```

2. Build and start all services:
    ```bash
    docker-compose up --build
    ```

3. Try the aggregation endpoint:
    ```bash
    curl -N \
         -H "requestId: my-trace-id" \
         -H "Accept: application/x-ndjson" \
         http://localhost:8083/orders/{userId}
    ```

---

### Simulating Product Info Service failure (for testing)

Stop the service to trigger timeout/fallback paths:
```bash
docker-compose stop product-info-service
```

Restore it:
```bash
docker-compose start product-info-service
```