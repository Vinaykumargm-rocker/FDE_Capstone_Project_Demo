# Product requirements: Book Worm

Book Worm is a single-store online book shop for India (prices in Rs., addresses and phone numbers in Indian formats).
This document says what the product must do and which parts exist today. Each requirement names the endpoint and the
test that covers it, so it can be checked. Related documents: [ARCHITECTURE](ARCHITECTURE.md),
[API-DOCUMENTATION](API-DOCUMENTATION.md), [DATABASE-SCHEMA](DATABASE-SCHEMA.md), [SECURITY](SECURITY.md),
[TESTING](TESTING.md), [DESIGN-SYSTEM](DESIGN-SYSTEM.md).

## 1. Users

| User | Goal | Signed in? |
|---|---|---|
| Guest | Browse and search the catalogue, read book pages and the store policies | No |
| Customer | Buy books, pay, track and return orders, keep a wishlist, ask for books the store does not carry | Yes, role `CUSTOMER` |
| Admin | Run the store: maintain books, authors and categories, answer book requests | Yes, role `ADMIN` |

An admin sees only the admin workspace (`/admin`). The customer screens (cart, orders, wishlist, book requests) are not
shown to an admin. The first admin is created from environment variables at startup; there is no default account.

## 2. Customer journey (capstone slides 3 to 10)

Login, select a category, search and filter, open a product page, add to the cart or wishlist, enter a delivery
address, see the Grand Total, pay, get a confirmation, then track, cancel, modify or return the order.

## 3. Functional requirements

### 3.1 Member

| Id | Requirement | Where |
|---|---|---|
| M1 | Register with name, email and a password of 8 to 72 characters containing a letter and a digit; log in; receive a JWT | `POST /api/auth/register`, `/login`, `GET /api/users/me` |
| M2 | Roles `CUSTOMER` and `ADMIN`; `/api/admin/**` answers 401 without a token and 403 for a customer | `SecurityConfig`, `AdminAndCatalogueIntegrationTest` |
| M3 | Guests see no `membersOnly` category and no book that is only in such categories (404 on the book endpoints) | `BookService`, `AdminAndCatalogueIntegrationTest` |
| M4 | Delivery addresses: state from the fixed list of 36 states and union territories, 6-digit PIN not starting with 0, Indian mobile number (`+91` optional, starts with 6 to 9) | `GET/POST/PUT/DELETE /api/addresses`, `GET /api/addresses/states`, `AddressValidationIntegrationTest` |

### 3.2 Catalogue

| Id | Requirement | Where |
|---|---|---|
| C1 | Browse by category and brand (a brand is the publisher); filter by language, format and price; search text; sort | `GET /api/books`, `/api/categories`, `/api/brands` |
| C2 | Book page: publisher, copies sold, rating, writer, reviews, related reads, tentative delivery date | `GET /api/books/{id}`, `/related`, `/reviews`, `GET /api/authors/{id}` |
| C3 | Recommended (from the customer's order history), bestsellers, new launches | `GET /api/books/recommended`, `/bestsellers`, `/new-launches` |
| C4 | Cross-sell ("Customers also bought") and up-sell ("Upgrade your pick") | `GET /api/books/{id}/cross-sell`, `/up-sell` |
| C5 | Reviews: 1 to 5 stars, text up to 100 characters, one per customer per book (409 on a repeat) | `POST /api/books/{id}/reviews` |

### 3.3 Cart, wishlist and pricing

| Id | Requirement | Where |
|---|---|---|
| K1 | Cart with quantity stepper and remove; wishlist add, remove, list | `/api/cart/**`, `/api/wishlist/**` |
| K2 | Grand Total: subtotal, 12% tax, delivery Rs. 40 (free from Rs. 500), coupon, gift points | `PricingService`, `PricingServiceTest` |
| K3 | Coupons are flat amounts with a minimum order value (`SAVE100`, `WELCOME50` are seeded) | `CouponRepository` |
| K4 | Gift points: 1 point is Rs. 1 off, 1 point is earned per Rs. 100 paid, redeemed only when the payment succeeds | `PaymentService` |

### 3.4 Order and payment

| Id | Requirement | Where |
|---|---|---|
| O1 | Create an order from the cart, then pay by credit card, debit card, UPI or wallet; the confirmation shows the result | `POST /api/orders`, `POST /api/orders/{id}/payments` |
| O2 | A declined payment answers 402 and the order stays `PENDING_PAYMENT` | `StoreApiIntegrationTest` |
| O3 | An unpaid order can be modified (address, lines, coupon, points); the order is re-priced | `PUT /api/orders/{id}` |
| O4 | Cancel within 48 hours of payment and before the shipment is `SHIPPED`; refund, restock and points are adjusted | `POST /api/orders/{id}/cancel` |
| O5 | Order history and Buy It Again | `GET /api/orders`, `POST /api/orders/{id}/buy-again` |
| O6 | Card data is validated but never stored (only a masked reference) | `PaymentInstrument` |
| O7 | One order is charged once, even with two simultaneous payment requests; stock never goes below 0 | `ShippingAndReturnsIntegrationTest`, V5 |

### 3.5 Shipping and returns

| Id | Requirement | Where |
|---|---|---|
| S1 | A paid order with physical books gets one forward shipment (CREATED, PACKED, SHIPPED, OUT_FOR_DELIVERY, DELIVERED); ebook-only orders have none | `GET /api/orders/{id}/shipments` |
| S2 | Customers can read shipment status but never change it; only the carrier integration moves it | `CarrierService`, `MockCarrier` |
| S3 | Return delivered physical books within 7 days of delivery; partial and repeated returns are allowed | `POST /api/orders/{id}/returns` |
| S4 | The refund covers the items only (never the delivery charge); stock and points are settled exactly once; a failed refund can be retried | `ReturnService`, `.../retry-refund` |

### 3.6 Book requests (customer asks, admin decides)

| Id | Requirement | Where |
|---|---|---|
| R1 | A customer can request a book the store does not carry: title, author and a required ISBN (400 if missing) | `POST /api/book-requests` |
| R2 | An ISBN-10 or ISBN-13 must have a valid checksum (400 otherwise); it is also looked up in Open Library. A failed lookup never blocks the request: it is saved as "not verified" | `Isbn`, `OpenLibraryBookLookup`, `BookRequestIntegrationTest` |
| R3 | A customer sees only their own requests and their status (`SUBMITTED`, `APPROVED`, `REJECTED`, `ADDED`) | `GET /api/book-requests`, `/{id}` |
| R4 | An admin lists all requests (filter by status) and sets the status and a note | `GET /api/admin/book-requests`, `PUT /api/admin/book-requests/{id}` |

### 3.7 Store administration (slide 4, "Store")

| Id | Requirement | Where |
|---|---|---|
| A1 | Admin manages books (create, edit, price, stock, delivery days, categories), authors (create, edit) and categories (create, edit, members-only flag) | `/api/admin/books`, `/authors`, `/categories` |
| A2 | Admin sees every book with its editable fields, including stock | `GET /api/admin/books` |
| A3 | Store policies (tax, delivery, cancellation, returns) are published read-only | `GET /api/store` |
| A4 | The admin UI has four tabs: Books, Authors, Categories, Book requests | `frontend/src/pages/Admin.jsx` |

There is deliberately no delete for books, authors or categories: orders keep a title and price snapshot, and a deleted
row would break history.

## 4. Non-functional requirements

| Area | Requirement | State |
|---|---|---|
| Contract | `docs/openapi.yaml` is written first and hand-maintained; a script compares it with the spec exported from the running app | Done, 54 operations |
| Security | JWT with no default secret, BCrypt passwords, role checks on the server, RFC 7807 errors. See [SECURITY](SECURITY.md) | Done |
| Data integrity | Flyway owns the schema; Hibernate only validates; optimistic locking and a row lock on payment; database checks for stock and one payment per order | Done |
| Quality | Tests on every business rule; JaCoCo report; CI runs backend tests and the UI build on every push | 62 tests, about 82% instruction coverage |
| Operability | Runs on PostgreSQL 14+ and Java 21; `scripts/verify.ps1` and `scripts/run-local.ps1` | Done |
| Look and feel | Dark IBM Carbon style, see [DESIGN-SYSTEM](DESIGN-SYSTEM.md) | Done |

## 5. Out of scope and known gaps

- Creating several stores (Book Worm is one store), per-plan entitlements (only guest versus signed in), carrier rate
  calculation, a real carrier or payment provider (both are mocks behind interfaces), login rate limiting, single-use
  coupons, expiry of unpaid orders, deleting catalogue rows.
- A customer-facing "book added" notification when an admin sets a request to `ADDED`: the customer sees the status
  when they open the page.
- The admin UI was built and compiles, and the endpoints behind it are tested, but the screens were not clicked through
  in a browser by the developer.
- The Open Library client was tested against a local fake server only; the developer's PC could not reach the real site.

## 6. Acceptance

A requirement is accepted when its endpoint is in `docs/openapi.yaml`, the named test passes in `mvn verify`, and the
behaviour is visible in Swagger UI, the Postman collection or the web UI. Run `scripts/verify.ps1` to check all of it.
