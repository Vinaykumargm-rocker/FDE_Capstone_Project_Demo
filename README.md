# Book Worm - E-Bookstore Backend

Backend for the "Book Worm" online bookstore (AI Specialist - Cloud FullStack capstone). It was designed from the
wireframes and architecture slide and built with an agentic IDE (IBM Bob) - see [AI_USAGE.md](AI_USAGE.md).

**Stack:** Java 21, Spring Boot 3.3, Spring Data JPA, Spring Security + JWT, PostgreSQL + Flyway, springdoc OpenAPI,
JUnit 5, JaCoCo, GitHub Actions.

More documentation: [product requirements](docs/PRODUCT-REQUIREMENTS.md) · [architecture](docs/ARCHITECTURE.md) ·
[database schema](docs/DATABASE-SCHEMA.md) · [API documentation](docs/API-DOCUMENTATION.md) ·
[design system](docs/DESIGN-SYSTEM.md) · [testing](docs/TESTING.md) · [security](docs/SECURITY.md) ·
[Postman collection](docs/bookworm.postman_collection.json) · [AI usage log](AI_USAGE.md) ·
screenshots in [docs/screenshots](docs/screenshots).

The repository has two parts: [ackend/](backend) (Spring Boot API, Maven, Flyway, tests) and [rontend/](frontend)
(React UI). Run Maven commands from ackend/.

## Customer journey covered

| Journey step (slides 3-10) | Endpoint(s) |
|---|---|
| Login / user authentication | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/users/me` |
| Select category, browse, search, filter (language, format, price), sort | `GET /api/categories`, `GET /api/books` |
| Product page: detail, author, reviews, related reads | `GET /api/books/{id}`, `/related`, `/reviews`, `GET /api/authors/{id}` |
| Cross-sell ("Customers also bought") and up-sell | `GET /api/books/{id}/cross-sell`, `GET /api/books/{id}/up-sell` |
| Store policies (tax, delivery, cancellation, returns) | `GET /api/store` |
| Catalogue maintenance (ADMIN only) | `POST/PUT /api/admin/categories`, `POST/PUT /api/admin/authors`, `GET/POST/PUT /api/admin/books` |
| Tentative delivery date | `estimatedDelivery` on every book payload |
| Recommended / bestsellers / new launches | `GET /api/books/recommended`, `/bestsellers`, `/new-launches` |
| Wishlist | `GET/POST/DELETE /api/wishlist/{bookId}` |
| Cart and Grand Total (tax, delivery, coupon, gift points) | `GET /api/cart`, `POST/PUT/DELETE /api/cart/items` |
| Delivery address (state from a fixed list of 36, PIN not starting with 0, Indian mobile number) | `GET/POST/PUT/DELETE /api/addresses`, `GET /api/addresses/states` |
| Place order, pay (credit/debit card, UPI, wallet), confirmation | `POST /api/orders`, `POST /api/orders/{id}/payments` |
| Order history, Buy It Again, cancel within 48 hours | `GET /api/orders`, `POST /api/orders/{id}/buy-again`, `POST /api/orders/{id}/cancel` |
| Modify an unpaid order (address, lines, coupon, gift points) | `PUT /api/orders/{id}` |
| Shipment tracking | `GET /api/orders/{id}/shipments` |
| Return items, track the return, retry a failed refund | `POST/GET /api/orders/{id}/returns`, `POST /api/orders/{id}/returns/{returnId}/retry-refund` |
| Request a book the store does not carry, track the request (the ISBN is required and is checked against Open Library) | `POST/GET /api/book-requests`, `GET /api/book-requests/{id}` |
| Review book requests (ADMIN only) | `GET /api/admin/book-requests`, `PUT /api/admin/book-requests/{id}` |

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
- **Modify order:** only while `PENDING_PAYMENT`. The request replaces address, lines, coupon and gift-point choice and
  the order is re-priced. Every modify bumps the order version, so a modify that races a payment either wins (the
  payment is refunded through the gateway and answers 409) or loses (409); the order is never paid in its old shape.
- **Shipments:** a paid order gets one `FORWARD` shipment for its **physical books only** (CREATED -> PACKED -> SHIPPED ->
  OUT_FOR_DELIVERY -> DELIVERED). An ebook-only order has no shipment. Customers can only read shipments; only the
  carrier integration moves them.
- **Cancel:** within 48 hours of payment. Once the forward shipment is SHIPPED the whole order (ebooks too) can no
  longer be cancelled; ebook-only orders are only bound by the 48-hour rule.
- **Roles and entitlement:** a user is a `CUSTOMER` (default) or an `ADMIN`. `/api/admin/**` answers 401 without a token
  and 403 for a customer. A category can be `membersOnly`: guests (no token) do not see it, nor books that are only in
  members-only categories (404 on the book endpoints); logged-in users see everything. Nothing is members-only in the
  seed data. Book Worm is a single store, so there is no "create store" call; `GET /api/store` publishes the policies.
- **Cross-sell / up-sell:** cross-sell = books bought together with this one in confirmed orders (most often first),
  topped up to 6 with other books by the same author; up-sell = same category, more expensive and rated at least as
  well (best rated first, then cheapest), at most 6. Neither contains the book itself.
- **Returns:** physical books of a DELIVERED order, within `app.returns.window-days` (default 7) **of the delivery
  timestamp**; ebooks cannot be returned. Partial and repeated returns are allowed, concurrent requests are serialised
  (row lock) so more copies than were bought can never be returned. Returns are auto-approved (there is no approval step).
  Status is visible in `GET /api/orders/{id}/returns`: REQUESTED -> PICKED_UP -> IN_TRANSIT -> RECEIVED -> REFUNDED.
  - The refund covers the items only: the **delivery charge is never refunded**, and across partial returns the total
    refunded never exceeds what was paid for those items (the last return takes the rounding remainder).
  - On receipt - exactly once - copies go back into stock (not for reason `DAMAGED`) and gift points are settled
    (redeemed points restored, earned points reversed, balance never below 0).
  - The gateway refund is a separate step. If it fails the return is `REFUND_FAILED`; retry it with
    `.../retry-refund` (or the mock carrier retries it). A retry never restocks or touches points again.

## Run locally

Prerequisites: JDK 21, Maven 3.9+, PostgreSQL 14+ (Community Edition).

1. Create the database (default credentials are `postgres` / `postgres`, change via environment variables below):
   ```
   psql -U postgres -c "CREATE DATABASE bookworm;"
   ```
2. Start the application from the `backend` folder (Flyway creates the tables from `db/migration`; demo books/coupons are seeded on first start):
   ```
   cd backend
   ./mvnw clean install      # or "mvn" if Maven is installed; on Windows use mvnw.cmd
   ./mvnw spring-boot:run
   ```
3. Open `http://localhost:8080/swagger-ui.html` or call the API with Insomnia/curl.

Configuration (environment variables, see `backend/src/main/resources/application.properties`):
`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `SERVER_PORT`, `APP_SHIPPING_MOCK_CARRIER_ENABLED`,
`APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD`.

### Reviewer setup: JWT secret and mock carrier

**`JWT_SECRET` has no default and the app will not start without it** (the tests and CI do not need it: the `test`
profile has its own). Pick 32+ random characters and set it in one of two ways:

```
# PowerShell                                  # bash
$env:JWT_SECRET = "<32+ random characters>"   export JWT_SECRET="<32+ random characters>"
```

or, for local runs only, put one line `app.jwt.secret=<32+ random characters>` in a git-ignored `backend/local.properties` file
(next to `pom.xml`; the app imports it from the folder it is started in, so start it from `backend/`). Changing the secret invalidates old tokens: log in again.

**Shipments only move when a carrier says so.** The bundled mock carrier is **off by default**, so a new order's shipment
stays `CREATED` (and a return stays `REQUESTED`) - which also means returns cannot be tried out until something delivers
the parcel. To try the whole flow end to end, switch the mock carrier on; every tick moves each open shipment one step
(a fresh order is DELIVERED after four ticks, a return is RECEIVED after three) and retries failed refunds:

```
# PowerShell                                                     # bash
$env:APP_SHIPPING_MOCK_CARRIER_ENABLED = "true"                  export APP_SHIPPING_MOCK_CARRIER_ENABLED=true
$env:APP_SHIPPING_MOCK_CARRIER_TICK_MS = "5000"   # optional      export APP_SHIPPING_MOCK_CARRIER_TICK_MS=5000
./mvnw spring-boot:run          # from backend/
```

(equivalently `app.shipping.mock-carrier.enabled=true` and `app.shipping.mock-carrier.tick-ms=5000` in
`backend/local.properties`). The default tick is 30 seconds. There is deliberately no endpoint for customers to change a shipment
status. The return window is `app.returns.window-days` (default 7).

### Admin account

There is no default admin. To get one, set both variables before starting the app; the account is created (or an existing
user with that email is promoted) at startup. Then log in on the web UI (an admin sees only the admin workspace at `/admin`)
or through `POST /api/auth/login` and use the token on `/api/admin/**`.

```
# PowerShell                                   # bash
$env:APP_ADMIN_EMAIL = "owner@example.com"     export APP_ADMIN_EMAIL=owner@example.com
$env:APP_ADMIN_PASSWORD = "<your password>"    export APP_ADMIN_PASSWORD="<your password>"
```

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
| Product page: details, writer, reviews, Related Reads, Customers also bought, Upgrade your pick | `/books/:id` |
| Cart + delivery address + Grand Total (coupon, gift points) | `/cart` |
| Payment (card / UPI / wallet) | `/pay/:orderId` |
| Purchase confirmation | `/confirmation/:orderId` |
| My Orders: Buy it Again, cancel within 48 h, modify unpaid order, shipment status, return items, retry refund | `/orders` |
| My Wishlist | `/wishlist` |
| Request a Book (form + my requests with status) | `/book-requests` |
| Admin workspace (ADMIN users only; they see nothing else): tabs Books, Authors, Categories, Book requests | `/admin` |
| Login / Register | `/login`, reached from the user icon in the navbar (Login first; "Register here" reveals the sign-up fields) |

The demo catalogue is 16 real books. Covers (by ISBN) and author photos (by author id) are loaded by the browser from Open Library (`covers.openlibrary.org`, free, no key); if an image cannot be loaded the UI falls back to a generated cover or an initials avatar. The catalogue is seeded only into an empty database: to get it on an existing install, drop and recreate the `bookworm` database and restart the backend.


## Tests

```
cd backend
mvn verify        # runs the tests and writes the JaCoCo report to backend/target/site/jacoco/index.html
# or, from the repository root, backend and UI together: powershell -File scripts/verify.ps1
```

- `PricingServiceTest` - unit tests for tax, delivery, coupon and gift-point rules.
- `StoreApiIntegrationTest` - MockMvc tests of the full journey (register, cart, order, payment, declined payment,
  cancel/refund, 48-hour rule, search, recommendations, Buy It Again, wishlist, reviews, validation and auth errors)
  against in-memory H2 (Flyway is disabled in the `test` profile; Hibernate builds the schema there).
- `AdminAndCatalogueIntegrationTest` - roles (401 / 403 / 201 on `/api/admin/**`), the admin bootstrap, catalogue
  maintenance, the admin book list and author edit, members-only hiding, cross-sell, up-sell and `/api/store`.
- `ShippingAndReturnsIntegrationTest` - modify order (including a modify racing a payment), shipments (ebook-only and
  mixed orders), cancel rules, return rules and window, refund maths (delivery excluded, partial returns, rounding),
  gift points never below 0, failed-refund retry (no double restock/points), two simultaneous return requests, and
  the mock carrier being off by default; a modify that races a payment waits for it and is rejected.
- `AddressValidationIntegrationTest` - the 36 states, PIN and phone rules.
- `BookRequestIntegrationTest` - ISBN checksum, verified / unverified / lookup-failed requests, own-requests-only,
  admin review and 403 for customers (Open Library is mocked).
- `OpenLibraryBookLookupTest` - the real HTTP client against a local fake server (redirect, 404, 500, unreachable).

GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs `mvn verify` (in `backend/`) and the front-end build on
every push and pull request.

## Working with IBM Bob

The repository carries its own Bob setup, so a fresh clone behaves the same way for anyone (open the folder in Bob and
trust the workspace, otherwise Bob ignores project settings, modes, skills and rules):

| Path | Purpose |
|---|---|
| [`AGENTS.md`](AGENTS.md) | Project guide Bob loads for every task: spec-first workflow, commands, code map, rules that must hold. |
| `.bob/rules/00-safety.md` | Hard rules for every mode: no secrets, no pushing unasked, never edit an applied migration. |
| `.bob/settings.json` + `.bob/hooks/guard.mjs` | A `PreToolUse` hook (needs Node) that blocks reading/writing `.env` and `local.properties`, editing an existing Flyway migration, force pushes, credentials in a git remote and printing `.env`. |
| `.bob/custom_modes.yaml` | Mode **API Designer (spec first)**: reads everything, edits only YAML/Markdown files under `docs/`, runs the spec check. |
| `.bob/skills/` | `spec-first-change`, `verify-bookworm`, `run-bookworm-demo` (auto-selected by their descriptions). |
| `.bob/agents/` | Read-only personas: `code-reviewer`, `api-contract-reviewer`, `test-case-designer`. |
| `.bob/mcp.json` | Project MCP servers. Empty on purpose: nothing in this project needs one, and a server with a token must live in your global `~/.bob/settings/mcp.json`, never in the repo. |
| `.bobignore` | Keeps `.env`, `local.properties`, keys and build output away from Bob's file tools. |
| [`scripts/`](scripts) | The commands the skills call: `verify.ps1` (backend tests + UI build), `run-local.ps1` (`-MockCarrier`, `-AdminEmail`, `-Frontend`), `check-spec.py` (spec check and drift check). |

These files were added **after** the application was built (the build used Bob's default modes and tools); they are not
evidence of how the code was written. See `AI_USAGE.md` section 14.

## Project structure

```
backend/src/main/java/com/bookworm
  config/      demo data seeder, admin bootstrap
  controller/  REST controllers (thin, validation only)
  dto/         request/response records
  entity/      JPA entities
  exception/   domain exceptions + RFC 7807 error handler
  repository/  Spring Data repositories
  security/    JWT service, filter, security configuration
  service/     business logic (pricing, cart, orders, payments, shipments, returns, catalogue)
  shipping/    mock carrier (scheduled, off by default)
  lookup/      Open Library ISBN check
  validation/  Indian state list, ISBN checksum
frontend/src
  pages/       customer screens; pages/admin/ holds the four admin tabs
```

## Design notes / known limitations

- Schema changes go through Flyway (`backend/src/main/resources/db/migration`); add a new `V7__...sql` file for each change
  (V1-V6 are applied and never edited).
  Hibernate runs with `ddl-auto=validate` and will refuse to start if entities and schema drift apart.
- Payment uses a mock gateway; a real provider means adding another `PaymentGateway` implementation and setting
  `app.payment.gateway`.
- `Book` has an optimistic-lock `@Version`, so two concurrent last-copy purchases cannot both succeed (the loser gets 409).
  `pay()` also locks the order row first, so two simultaneous payments of one order charge once. V5 adds database checks
  (stock never negative, one payment per order). Limits are listed in `docs/ARCHITECTURE.md`.
- Book requests call Open Library (free, no key) to check the required ISBN. A failure or timeout never blocks the
  request; it is saved as "not verified". Turn the call off with `app.book-lookup.enabled=false`.
- Carrier integration is a mock: statuses come from `CarrierService` (driven by the optional mock carrier), not from a
  real carrier API or webhook. Returns are auto-approved.
- Not implemented: deleting books, authors or categories (orders keep snapshots), per-plan entitlements (only guest vs
  logged-in), carrier rate calculation, a real carrier, login rate limiting, single-use coupons, expiry of unpaid orders
  (see `docs/ARCHITECTURE.md` and `docs/SECURITY.md`). The admin UI is a UI rule only: the server still lets an admin call
  customer endpoints. The slide 11 "ICA" test generator was not run; an input pack is in `docs/TESTING.md`.
