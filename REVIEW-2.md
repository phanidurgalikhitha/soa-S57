# OmniStock: Project Review 2

Review 2 focus: working microservices, service discovery, JWT security, API gateway integration, testing and a live demonstration.

## What changed since Review 1

| Area | Review 1 | Review 2 |
| --- | --- | --- |
| Service discovery | Services registered with Eureka, but the gateway and order-service used hard-coded `localhost:port` | Gateway routes use `lb://<service-name>`; order-service calls `http://inventory-service` through a load-balanced `RestClient` |
| Authentication | Plain-text passwords, login returned a bare token string (or `null`) | BCrypt-hashed passwords, JSON login response, `401` for bad credentials, `409` for duplicate users |
| Authorization | None | Gateway validates the JWT on every request; DELETE needs the `ADMIN` role |
| Gateway | Plain routing | Routing plus a global JWT filter, JSON `401`/`403` errors, `X-User-Name` / `X-User-Role` forwarded downstream |
| Validation | None | Bean Validation on all request bodies (`400` with field-level messages) |
| Error handling | `null` bodies and `500` errors | Proper `404`, `409`, `400`, `503` JSON errors from every service |
| Order/Inventory integration | An order for more stock than available was still saved | Inventory returns `409` when stock is short and order-service does not save the order |
| Concurrency | Read-then-write stock update | Pessimistic write lock while reducing stock |
| Configuration | Credentials hard-coded | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `EUREKA_URL`, `ADMIN_PASSWORD` environment overrides with local defaults |
| Testing | One empty `contextLoads` test per service | 89 unit and API tests with positive and negative cases |

## Architecture

```text
Client (Postman / curl)
  |
API Gateway :8080   <- JWT filter: validates token, checks role, forwards X-User-* headers
  |-- lb://auth-service       :8084 --> omnistock_auth       (public: /auth/login, /auth/register)
  |-- lb://product-service    :8081 --> omnistock_product
  |-- lb://inventory-service  :8082 --> omnistock_inventory
  `-- lb://order-service      :8083 --> omnistock_order
                                  `--> inventory-service (via Eureka) to reduce stock

Eureka Server :8761 - every service registers here and the gateway/order-service look services up here.
```

## Security flow

1. `POST /auth-service/auth/register` creates a `USER` account (password stored as a BCrypt hash).
2. `POST /auth-service/auth/login` returns `{ "token": "...", "tokenType": "Bearer", ... }`. The token is HS256-signed, expires in 1 hour and carries the username and role.
3. Every other request must send `Authorization: Bearer <token>`.
4. The gateway rejects the request with `401` (missing, malformed, expired or forged token) or `403` (a `USER` trying to DELETE). Valid requests are forwarded with the verified identity in headers.
5. A default `admin` account (password from `ADMIN_PASSWORD`, default `Admin@123`) is created on first start to demonstrate role-based access.

## Start-up order

1. MySQL running with schemas `omnistock_auth`, `omnistock_product`, `omnistock_inventory`, `omnistock_order`
2. `eureka-server` (8761)
3. `auth-service`, `product-service`, `inventory-service`, `order-service`
4. `api-gateway` (8080)

Confirm all four services plus the gateway show as UP at http://localhost:8761.

## Demo script (all calls go through the gateway on port 8080)

```bash
# 1. No token -> 401
curl -i http://localhost:8080/product-service/products

# 2. Register and log in
curl -i -X POST http://localhost:8080/auth-service/auth/register \
  -H "Content-Type: application/json" -d '{"username":"alice","password":"secret123"}'

curl -s -X POST http://localhost:8080/auth-service/auth/login \
  -H "Content-Type: application/json" -d '{"username":"alice","password":"secret123"}'
# copy the token value
TOKEN=<paste token>

# 3. Wrong password -> 401, duplicate register -> 409, short password -> 400
curl -i -X POST http://localhost:8080/auth-service/auth/login \
  -H "Content-Type: application/json" -d '{"username":"alice","password":"wrong"}'

# 4. Create a product (201), then an inventory record for it
curl -i -X POST http://localhost:8080/product-service/products \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Keyboard","description":"Mechanical","price":59.99,"quantity":10}'

curl -i -X POST http://localhost:8080/inventory-service/inventory \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"productId":1,"warehouse":"Main","quantity":10,"reorderLevel":3}'

# 5. Validation error -> 400 with a field message
curl -i -X POST http://localhost:8080/product-service/products \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"","price":-1}'

# 6. Place an order -> 201 and stock drops from 10 to 7
curl -i -X POST http://localhost:8080/order-service/orders \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":3,"customerName":"Alice"}'
curl -s http://localhost:8080/inventory-service/inventory -H "Authorization: Bearer $TOKEN"

# 7. Order more than is available -> 409 and NO order is saved
curl -i -X POST http://localhost:8080/order-service/orders \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":500,"customerName":"Alice"}'

# 8. Order for a product with no inventory -> 404
curl -i -X POST http://localhost:8080/order-service/orders \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"productId":999,"quantity":1,"customerName":"Alice"}'

# 9. Normal user tries to delete -> 403
curl -i -X DELETE http://localhost:8080/product-service/products/1 -H "Authorization: Bearer $TOKEN"

# 10. Log in as admin, delete -> 200
curl -s -X POST http://localhost:8080/auth-service/auth/login \
  -H "Content-Type: application/json" -d '{"username":"admin","password":"Admin@123"}'
# use the admin token for the DELETE call
```

Optional resilience demo: stop `inventory-service` in Eureka/STS and place an order. The order service returns `503` and nothing is saved.

## Test summary

Run the unit and API tests (no database or Eureka needed):

```bash
cd <service-folder>
mvn test "-Dtest=!*ApplicationTests"
```

| Module | Tests | What is covered |
| --- | --- | --- |
| auth-service | 20 | BCrypt hashing, register/login success and failure, duplicate user, token generation, expired/forged/garbage token rejection, request validation, `201/400/401/409` responses, admin seeding |
| product-service | 20 | CRUD logic, not-found handling, validation (blank name, negative price, missing price), bad path value, `200/201/400/404` responses |
| inventory-service | 23 | Add/update/delete, duplicate product, stock reduction (normal, to zero, below reorder level), insufficient stock, unknown product, invalid quantity, `200/201/400/404/409` responses |
| order-service | 16 | Order creation, stock-reduction call, order not saved on insufficient stock / unknown product / inventory service down, validation, `201/400/404/409/503` responses |
| api-gateway | 10 | Public paths, missing/invalid/expired/forged token, valid token forwarded with user headers, `403` for DELETE as USER, DELETE allowed for ADMIN |

The `*ApplicationTests` context-load tests also exist and need MySQL running locally.

## Known limitations / future work

- Downstream services trust the gateway; ports 8081-8084 should not be exposed publicly in a real deployment.
- Stock reduction and order save are not one distributed transaction. If saving the order fails after stock was reduced, a compensating call (or a saga / event-driven flow) would be needed.
- The product service keeps its own `quantity` field alongside inventory-service stock; inventory-service is the source of truth for availability.
- Refresh tokens, token revocation and a centralised config server are not implemented.
