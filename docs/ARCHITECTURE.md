# Architecture

Book Worm is a three-part system: a React single-page app, a Spring Boot REST API and a PostgreSQL database. Related:
[PRODUCT-REQUIREMENTS](PRODUCT-REQUIREMENTS.md), [DATABASE-SCHEMA](DATABASE-SCHEMA.md),
[API-DOCUMENTATION](API-DOCUMENTATION.md), [SECURITY](SECURITY.md), [TESTING](TESTING.md).

## 1. System view

```mermaid
flowchart LR
    Browser["React + Vite UI<br/>frontend/ (port 5173)"] -- "/api/** (Vite proxy)" --> API["Spring Boot API<br/>backend/ (port 8080)"]
    API --> DB[("PostgreSQL<br/>Flyway migrations")]
    API -. "payment" .-> Gateway["PaymentGateway<br/>(mock)"]
    API -. "shipments" .-> Carrier["CarrierService<br/>(mock carrier, off by default)"]
    API -. "ISBN check" .-> OL["Open Library<br/>(configured host, soft check)"]
    Swagger["Swagger UI / OpenAPI"] --- API
```

The browser also loads cover and author images directly from `covers.openlibrary.org`; the API only stores the URLs. Solid lines are always used. Dotted lines are integrations behind an interface: the payment gateway and the carrier are
mocks, Open Library is a real HTTP call that may fail without breaking the request.

## 2. Repository layout

```
backend/    Spring Boot 3.3, Java 21, Maven wrapper, Flyway scripts, tests
frontend/   React + Vite UI (own package.json)
docs/       openapi.yaml (hand-written contract), these documents, Postman collection, screenshots
scripts/    verify.ps1, run-local.ps1, check-spec.py
.github/    CI workflow
.bob/       IBM Bob project setup (rules, hooks, skills, agents)
```

Everything that runs on the server is inside `backend/`: run Maven commands from that folder, and put the git-ignored
`local.properties` there too.

## 3. Backend layers

Package `com.bookworm`:

| Package | Role |
|---|---|
| `controller` | Thin REST layer: bind and validate the request, call one service, return a DTO |
| `service` | Business rules: pricing, cart, orders, payment, shipments, returns, catalogue, admin, book requests |
| `repository` | Spring Data JPA interfaces, including the row-locking query `findForPayment` |
| `entity` | JPA entities (`User`, `Book`, `PurchaseOrder`, `Payment`, `Shipment`, `OrderReturn`, `NewBookRequest`, ...) |
| `dto` | Request and response records; `@Schema` names match `docs/openapi.yaml` |
| `security` | `SecurityConfig`, `JwtService`, `JwtAuthFilter` |
| `payment` | `PaymentGateway` interface, `MockPaymentGateway`, `PaymentInstrument` (validation, masking) |
| `shipping` | `MockCarrier`, a scheduled job that is off by default |
| `lookup` | `BookLookup` interface and `OpenLibraryBookLookup` |
| `validation` | `@IndianState` (36 states and union territories) and the `Isbn` checksum |
| `exception` | Domain exceptions and `GlobalExceptionHandler` (RFC 7807 problem documents) |
| `config` | `DataSeeder` (demo books and coupons), `AdminBootstrap`, `OpenApiConfig` |

Rule: controllers hold no business logic; services own transactions; entities are never returned from controllers.

## 4. The slide 4 areas in code

| Area | Code |
|---|---|
| Member | `AuthController`, `AuthService`, `JwtService`, `User` with role, `AddressController`, `AddressService`, `AdminBootstrap` |
| Store | `StoreController` (`GET /api/store`, read-only policies), `AdminController`, `AdminService` (books, authors, categories) |
| Catalog | `BookController`, `BookService`, `Book`, `Author`, `Category` (`membersOnly`), `Review` |
| Cart and wishlist | `CartController`, `CartService`, `WishlistController`, `WishlistService`, `PricingService` |
| Order | `OrderController`, `OrderService` (create, modify, cancel, buy again), `PurchaseOrder`, `OrderItem` |
| Payment | `PaymentService`, `PaymentGateway` and `MockPaymentGateway`, `Payment` |
| Shipping | `ShippingController`, `ShipmentService`, `ReturnService`, `ReturnPolicy`, `CarrierService`, `MockCarrier`, `Shipment`, `OrderReturn` |
| Book requests | `NewBookRequestController`, `NewBookRequestService`, `OpenLibraryBookLookup`, admin review in `AdminController` |

## 5. Frontend

- React with React Router, plain CSS ([DESIGN-SYSTEM](DESIGN-SYSTEM.md)), no state library: `store.jsx` holds the user,
  the cart count and toasts; `api.js` adds the bearer token and turns problem documents into messages.
- Vite proxies `/api` to `http://localhost:8080`, so the browser never makes a cross-origin call and the API has no CORS
  configuration.
- `App.jsx` chooses the route set by role: an admin gets only `/admin`, everyone else gets the shop routes.
- `pages/Admin.jsx` is a tab container over `pages/admin/BooksTab`, `AuthorsTab`, `CategoriesTab`, `RequestsTab`.

## 6. Main flows

### Checkout and payment

```mermaid
sequenceDiagram
    participant UI
    participant Order as OrderService
    participant Pay as PaymentService
    participant GW as PaymentGateway
    participant DB
    UI->>Order: POST /api/orders (address, coupon, points)
    Order->>DB: re-price from the cart, save PENDING_PAYMENT
    UI->>Pay: POST /api/orders/{id}/payments
    Pay->>DB: SELECT order FOR UPDATE
    Pay->>GW: charge
    GW-->>Pay: approved or declined
    alt declined
        Pay-->>UI: 402, order stays PENDING_PAYMENT
    else approved
        Pay->>DB: stock, points, payment row, CONFIRMED, forward shipment, clear cart
        Pay-->>UI: 200 with confirmation message
    end
```

If the database commit fails after the gateway charged (for example a version clash on the last copy), the charge is
refunded through the gateway (`compensate`) and the customer gets 409.

### Shipping and returns

A paid order with physical books gets a `FORWARD` shipment. Only `CarrierService` moves a status; the mock carrier calls
it on a timer when `app.shipping.mock-carrier.enabled=true`. A return is allowed for a DELIVERED order within
`app.returns.window-days` (7) of the delivery timestamp. On receipt, once only, stock and gift points are settled, and
the gateway refund is a separate step so a failed refund can be retried without restocking again.

### Book request

The customer posts title, author and an ISBN (required, 400 if missing). The ISBN checksum is checked first (400 on failure). The Open Library
call runs outside the database transaction with a 3 second timeout (`app.book-lookup.timeout-ms`); a failure only sets
`verified=false`. An admin then moves the request through `SUBMITTED`, `APPROVED`, `REJECTED`, `ADDED`.

## 7. Concurrency

| Risk | Control |
|---|---|
| Two payments of one order | `findForPayment` locks the order row; the second waits and sees the new state; the customer is charged once |
| A modify racing a payment | The modify waits for the lock and is rejected with 409 because the order is already paid |
| Last copy bought twice | `@Version` on `Book`; the loser gets 409 and the charge is refunded |
| Gift points changed during payment | `@Version` on `User`; same compensation |
| Two returns for the same items | The order row is locked while a return is created |
| Two admins editing one book or request | `@Version` on `Book` and `NewBookRequest`; 409 |
| A bug storing impossible data | V5: `stock >= 0` check and a unique `payment.order_id` |

Known limits: the gateway call runs inside the database transaction, so the order row and one connection stay busy while
the gateway answers; stock is checked at payment, not reserved when the order is created; unpaid orders never expire; a
coupon can be reused.

## 8. Configuration

All keys are in `backend/src/main/resources/application.properties` and can be set as environment variables.

| Key (env var) | Default | Purpose |
|---|---|---|
| `spring.datasource.url` (`DB_URL`), `DB_USERNAME`, `DB_PASSWORD` | local PostgreSQL, `postgres` / `postgres` | Database |
| `app.jwt.secret` (`JWT_SECRET`) | none; the app will not start | Token signing key, 32+ characters |
| `app.jwt.expiration-minutes` | 120 | Token lifetime |
| `app.shipping.mock-carrier.enabled`, `.tick-ms` | `false`, 30000 | Mock carrier |
| `app.returns.window-days` | 7 | Return window |
| `app.book-lookup.enabled`, `.timeout-ms` | `true`, 3000 | Open Library check |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | unset | Create or promote the first admin at startup |

## 9. Build and delivery

- `scripts/verify.ps1` runs `backend/mvnw -B verify` (tests and JaCoCo) and the UI build, as CI does.
- `.github/workflows/ci.yml` has two jobs, `backend` (working directory `backend`, uploads the JaCoCo report) and
  `frontend` (`npm ci`, `npm run build`), on every push and pull request.
- Tests use in-memory H2 with Flyway off; production uses PostgreSQL with Flyway on and `ddl-auto=validate`. See
  [TESTING](TESTING.md) for what that difference means.

## 10. Decisions and trade-offs

| Decision | Reason | Cost |
|---|---|---|
| Spec first, hand-written `openapi.yaml` | The contract is reviewed before code; a script catches drift | Two places to keep in step; the script checks operations, ids and schema fields only |
| Flyway owns the schema, Hibernate only validates | Reviewable, repeatable schema changes | Entities and migrations must be edited together |
| Mock payment and carrier behind interfaces | No real provider is available; the rules are still testable | No real-world settlement or webhooks |
| Admin separation in the UI plus server roles | Matches the product rule that an admin manages the store | The server still lets an admin call customer endpoints; only the UI keeps them apart |
| No delete in the admin API | Orders keep snapshots; deleting would break history | Wrong rows can only be edited |
| Open Library as a soft check | The request is more important than the verification | A typo in an ISBN that passes the checksum is saved as "not verified" |
