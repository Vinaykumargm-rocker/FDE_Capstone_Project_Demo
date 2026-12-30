# Book Worm - E-Bookstore Backend

Backend for the "Book Worm" online bookstore (AI Specialist - Cloud FullStack capstone). It was designed from the
wireframes and architecture slide and built with an agentic IDE (IBM Bob) - see [AI_USAGE.md](AI_USAGE.md).

**Stack:** Java 21, Spring Boot 3.3, Spring Data JPA, Spring Security + JWT, PostgreSQL + Flyway, springdoc OpenAPI,
JUnit 5, JaCoCo, GitHub Actions.

More documentation: [data model + wireframe traceability](docs/DESIGN.md) ·
[3-minute walkthrough script](docs/WALKTHROUGH.md) · [Postman collection](docs/bookworm.postman_collection.json) ·
[AI usage log](AI_USAGE.md) · screenshots in [docs/screenshots](docs/screenshots).

## Customer journey covered

| Journey step (slides 3-10) | Endpoint(s) |
|---|---|
| Login / user authentication | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/users/me` |
| Select category, browse, search, filter (language, format, price), sort | `GET /api/categories`, `GET /api/books` |
| Product page: detail, author, reviews, related reads | `GET /api/books/{id}`, `/related`, `/reviews`, `GET /api/authors/{id}` |
| Tentative delivery date | `estimatedDelivery` on every book payload |
| Recommended / bestsellers / new launches | `GET /api/books/recommended`, `/bestsellers`, `/new-launches` |
| Wishlist | `GET/POST/DELETE /api/wishlist/{bookId}` |
| Cart and Grand Total (tax, delivery, coupon, gift points) | `GET /api/cart`, `POST/PUT/DELETE /api/cart/items` |
| Delivery address | `GET/POST/PUT/DELETE /api/addresses` |
| Place order, pay (credit/debit card, UPI, wallet), confirmation | `POST /api/orders`, `POST /api/orders/{id}/payments` |
| Order history, Buy It Again, cancel within 48 hours | `GET /api/orders`, `POST /api/orders/{id}/buy-again`, `POST /api/orders/{id}/cancel` |

Full contract: [docs/openapi.yaml](docs/openapi.yaml). When the app runs, Swagger UI is at
`http://localhost:8080/swagger-ui.html`.

## Business rules

- Tax 12%; delivery Rs. 40, free when the subtotal is Rs. 500 or more.
- Coupons are flat-amount with a minimum order value (seeded: `SAVE100` min Rs. 400, `WELCOME50`).
- Gift points: 1 point = Rs. 1 off; 1 point is earned per Rs. 100 paid. Points are redeemed when the payment succeeds.
- Payment goes through a `PaymentGateway` interface (`com.bookworm.payment`). The bundled **mock gateway** is active by
  default (`app.payment.gateway=mock`); a real provider would be another implementation of the interface. Card data is
  validated (Luhn, CVV, expiry) but never stored - only a masked reference.
  - Success: `4111 1111 1111 1111`, any 3-digit CVV, future expiry `MM/yyyy`.
  - Declined (HTTP 402, order stays pending): cards ending `0002`, `9995` (insufficient funds), `0069`, `0119`;
    UPI ids starting `fail@`; wallet payments above Rs. 10,000.
  - Cancelling an order calls the gateway refund and stores its reference (`mock_rfd_...`).
- Validation: password 8-72 characters with a letter and a digit; text fields have maximum lengths; search text is
  limited to 100 characters with `%`/`_` matched literally; `minPrice` must not exceed `maxPrice`; unknown `sort`
  values are rejected (400); one review per user per book (409).
- Errors are RFC 7807 problem documents: 400 validation, 401 auth, 402 payment declined, 404, 409 conflict (including
  optimistic-lock clashes on `Book`).
- An order is `PENDING_PAYMENT` until paid, then `CONFIRMED`. It can be cancelled within 48 hours of payment; the payment
  is marked `REFUNDED`, stock is restored and gift points are adjusted.
- The cart is cleared (for the purchased books) only after a successful payment.

## Run locally

Prerequisites: JDK 21, Maven 3.9+, PostgreSQL 14+ (Community Edition).

1. Create the database (default credentials are `postgres` / `postgres`, change via environment variables below):
   ```
   psql -U postgres -c "CREATE DATABASE bookworm;"
   ```
2. Start the application (Flyway creates the tables from `db/migration`; demo books/coupons are seeded on first start):
   ```
   ./mvnw clean install      # or "mvn" if Maven is installed; on Windows use mvnw.cmd
   ./mvnw spring-boot:run
   ```
3. Open `http://localhost:8080/swagger-ui.html` or call the API with Insomnia/curl.

Configuration (environment variables, see `src/main/resources/application.properties`):
`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `SERVER_PORT`.

**`JWT_SECRET` has no default and the app will not start without it.** Use 32+ random characters, either as an
environment variable (`$env:JWT_SECRET="..."` in PowerShell, `export JWT_SECRET=...` elsewhere) or, for local runs only,
as a line `app.jwt.secret=...` in a git-ignored `local.properties` file next to `pom.xml`.

## Quick API walkthrough

```
# 1. register (returns a JWT)
curl -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"name":"Asha","email":"asha@example.com","password":"password123"}'

# 2. browse (public)
curl "localhost:8080/api/books?category=Self-help&sort=price_asc"

# 3. add to cart, create address, order, pay (use the token from step 1)
curl -X POST localhost:8080/api/cart/items -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"bookId":1,"quantity":2}'
```

## Web UI (React + Vite)

A UI that follows the wireframes lives in [`frontend/`](frontend). It talks to the API above through a Vite dev-server
proxy (`/api` -> `http://localhost:8080`), so no CORS setup is needed.

```
cd frontend
npm install
npm run dev        # http://localhost:5173  (backend must be running on :8080)
npm run build      # production bundle in frontend/dist
```

| Screen (wireframe) | Route |
|---|---|
| Catalogue: categories, search/filters/sort, Recommended, Bestsellers, New Launches | `/` |
| Product page: details, writer, reviews, Related Reads | `/books/:id` |
| Cart + delivery address + Grand Total (coupon, gift points) | `/cart` |
| Payment (card / UPI / wallet) | `/pay/:orderId` |
| Purchase confirmation | `/confirmation/:orderId` |
| My Orders: Buy it Again, cancel within 48 h | `/orders` |
| My Wishlist | `/wishlist` |
| Login / Register | `/login` |

Book covers are generated placeholders because the seed data has no image URLs.


## Tests

```
mvn verify        # runs the tests and writes the JaCoCo report to target/site/jacoco/index.html
```

- `PricingServiceTest` - unit tests for tax, delivery, coupon and gift-point rules.
- `StoreApiIntegrationTest` - MockMvc tests of the full journey (register, cart, order, payment, declined payment,
  cancel/refund, 48-hour rule, search, recommendations, Buy It Again, wishlist, reviews, validation and auth errors)
  against in-memory H2 (Flyway is disabled in the `test` profile; Hibernate builds the schema there).

GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs `mvn verify` and the front-end build on
every push and pull request.

## Project structure

```
src/main/java/com/bookworm
  config/      demo data seeder
  controller/  REST controllers (thin, validation only)
  dto/         request/response records
  entity/      JPA entities
  exception/   domain exceptions + RFC 7807 error handler
  repository/  Spring Data repositories
  security/    JWT service, filter, security configuration
  service/     business logic (pricing, cart, orders, payments, catalogue)
```

## Design notes / known limitations

- Schema changes go through Flyway (`src/main/resources/db/migration`); add a new `V2__...sql` file for each change.
  Hibernate runs with `ddl-auto=validate` and will refuse to start if entities and schema drift apart.
- Payment uses a mock gateway; a real provider means adding another `PaymentGateway` implementation and setting
  `app.payment.gateway`.
- `Book` has an optimistic-lock `@Version`, so two concurrent last-copy purchases cannot both succeed (the loser gets 409).
- Not implemented: roles/entitlements, store and catalog admin, modify/return order, shipments, login rate limiting, single-use coupons, expiry of unpaid orders (see `docs/DESIGN.md`).
