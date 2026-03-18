# Order Aggregation Service API contract

### GET /orders/{userId}

Fetches all orders for the given user, enriches each with product info, and streams the result as NDJSON.
Each `AggregatedOrder` is emitted as soon as it is assembled — the client does not need to wait for the full response.

If the Product Info Service is unavailable or times out, `productName` and `productId` are omitted from the affected items instead of failing the whole stream.

**Path params:**

* `userId` - [string] _required_

**Request headers:**

* `Accept: application/x-ndjson` - _required_
* `requestId` - [string] _optional_ — propagated through logs for tracing; auto-generated if omitted

**Response headers:**

* `Content-Type: application/x-ndjson`

**Response body:**

```
{<aggregated_order>}
{<aggregated_order>}
...
{<aggregated_order>}
```

### AggregatedOrder model

```
{
    orderNumber:  string,
    userName:     string,
    phoneNumber:  string,
    productCode:  string,
    productName:  string,   // omitted if Product Info Service failed or timed out
    productId:    string    // omitted if Product Info Service failed or timed out
}
```

### Example

```bash
curl -N \
     -H "requestId: my-trace-id" \
     -H "Accept: application/x-ndjson" \
     http://localhost:8083/orders/user123
```
