# Database schema

PostgreSQL 14 or newer. The schema belongs to Flyway: the scripts in
[`backend/src/main/resources/db/migration`](../backend/src/main/resources/db/migration) are the source of truth, and
Hibernate runs with `ddl-auto=validate`, so the app refuses to start if an entity and the schema disagree. A migration
that has been applied is never edited; a change is a new `V<n>` file (the next is `V7`). Related:
[ARCHITECTURE](ARCHITECTURE.md), [API-DOCUMENTATION](API-DOCUMENTATION.md).

## 1. Migrations

| Version | File | What it does |
|---|---|---|
| V1 | `V1__init.sql` | All base tables: users, address, author, book, category, book_categories, cart_item, wishlist_item, review, coupon, orders, order_item, payment |
| V2 | `V2__optimistic_locking.sql` | `version` column on `users` and `orders` |
| V3 | `V3__shipments_and_returns.sql` | `shipment`, `order_return`, `return_item` |
| V4 | `V4__roles_and_entitlements.sql` | `users.role` (`CUSTOMER` or `ADMIN`) and `category.members_only` |
| V5 | `V5__payment_constraints.sql` | `check (stock >= 0)` on `book`; unique `payment.order_id` |
| V6 | `V6__new_book_requests.sql` | `new_book_request` with indexes on user and status |

## 2. ER diagram

```mermaid
erDiagram
    USERS ||--o{ ADDRESS : has
    USERS ||--o{ CART_ITEM : keeps
    USERS ||--o{ WISHLIST_ITEM : saves
    USERS ||--o{ REVIEW : writes
    USERS ||--o{ ORDERS : places
    USERS ||--o{ NEW_BOOK_REQUEST : asks_for
    AUTHOR ||--o{ BOOK : writes
    BOOK }o--o{ CATEGORY : "book_categories"
    BOOK ||--o{ CART_ITEM : in
    BOOK ||--o{ WISHLIST_ITEM : in
    BOOK ||--o{ REVIEW : receives
    BOOK ||--o{ ORDER_ITEM : sold_as
    BOOK ||--o{ RETURN_ITEM : returned_as
    ORDERS ||--|{ ORDER_ITEM : contains
    ORDERS ||--o| PAYMENT : paid_by
    ORDERS ||--o{ SHIPMENT : ships_in
    ORDERS ||--o{ ORDER_RETURN : returned_by
    ORDER_RETURN ||--|{ RETURN_ITEM : lists
    ORDER_RETURN ||--o| SHIPMENT : "sent back in"

    USERS { bigint id PK
            string email UK
            string password_hash
            string role "CUSTOMER, ADMIN"
            int gift_points
            bigint version }
    CATEGORY { bigint id PK
               string name UK
               boolean members_only "hidden from guests" }
    BOOK { bigint id PK
           string title
           numeric price
           int stock "check >= 0"
           int delivery_days
           bigint version "optimistic lock" }
    ORDERS { bigint id PK
             string status "PENDING_PAYMENT, CONFIRMED, CANCELLED"
             numeric total
             timestamp paid_at
             bigint version }
    PAYMENT { bigint id PK
              bigint order_id UK
              string method "CREDIT_CARD, DEBIT_CARD, UPI, WALLET"
              string status "SUCCESS, REFUNDED"
              string payment_reference
              string refund_reference }
    SHIPMENT { bigint id PK
               string type "FORWARD, RETURN"
               string status "CREATED to DELIVERED, CANCELLED, RETURN_REQUESTED to RETURN_RECEIVED"
               bigint return_id FK "RETURN shipments only"
               timestamp delivered_at "return window starts here" }
    ORDER_RETURN { bigint id PK
                   string status "REQUESTED to RECEIVED, REFUND_FAILED, REFUNDED"
                   string reason
                   numeric refund_amount "fixed at creation, excludes delivery"
                   int points_restored
                   int points_reversed
                   int refund_attempts }
    RETURN_ITEM { bigint id PK
                  int quantity }
    NEW_BOOK_REQUEST { bigint id PK
                       string title
                       string author "free text"
                       string isbn "required by the API, checksum-validated; nullable for old rows"
                       boolean verified "found in Open Library"
                       string status "SUBMITTED, APPROVED, REJECTED, ADDED"
                       string admin_note
                       bigint version "optimistic lock" }
    COUPON { bigint id PK
             string code UK
             numeric discount_amount
             numeric min_order_value }
```

`COUPON` is looked up by code when an order is priced and the code is copied onto `orders.coupon_code`, so there is no
foreign key. `order_item` keeps a title and unit-price snapshot, and `return_item` keeps a title, so history survives
catalogue edits.

## 3. Tables

| Table | Purpose | Keys and constraints |
|---|---|---|
| `users` | Customers and admins | `email` unique; `role` check; `gift_points` balance |
| `address` | Delivery addresses of a user | `user_id` required; state, PIN and phone are validated in the API, not by a column check |
| `author` | Writers shown on "My Writers" and book pages | `name` required, `bio` up to 1000 characters |
| `category` | Catalogue categories | `name` unique; `members_only` hides it from guests |
| `book` | The catalogue | `author_id` required; `book_format` check (`PAPERBACK`, `HARDCOVER`, `EBOOK`); `stock >= 0`; `version` |
| `book_categories` | Many-to-many book and category | Primary key (`book_id`, `category_id`) |
| `cart_item` | Cart lines | Unique (`user_id`, `book_id`) |
| `wishlist_item` | Wishlist | Unique (`user_id`, `book_id`) |
| `review` | Star rating and text (100 characters) | One per user per book is enforced by the service (409) |
| `coupon` | Flat discount codes | `code` unique; `min_order_value`; optional `expires_on`; `active` |
| `orders` | An order with its price breakdown (subtotal, tax, delivery, coupon, points, total) and shipping address text | `status` check; `version` |
| `order_item` | Order lines with title and unit price snapshot, and estimated delivery date | `order_id`, `book_id` |
| `payment` | One payment per order | `order_id` unique (V5); `status` check; masked instrument only |
| `shipment` | Forward and return shipments | `type` and `status` checks; `order_id` and optional `return_id` foreign keys |
| `order_return` | A return request with refund state | `status` and `reason` checks; `refund_amount`, points restored and reversed, `refund_attempts` |
| `return_item` | Books and quantities in a return | Foreign keys to `order_return` and `book` |
| `new_book_request` | A customer's request for a book the store lacks | `status` check; indexes on `user_id` and `status`; `version` |

## 4. Rules enforced in the database

| Rule | How |
|---|---|
| Stock is never negative | `ck_book_stock_non_negative` (V5) |
| An order has at most one payment row (a refund updates that row) | `uk_payment_order` (V5) |
| One cart line and one wishlist line per user and book | Unique constraints (V1) |
| Valid status and enum values | `check` constraints on `status`, `method`, `type`, `reason`, `book_format`, `role` |
| Lost updates on books, orders, users and requests | `version` column, JPA `@Version` |

Tests run on H2 with Flyway off, so the entities also declare the same checks (`@Check` on `Book`, a unique `order_id`
on `Payment`); otherwise the tests would not see them.

## 5. Seed data

`DataSeeder` inserts 20 categories, 14 authors, 16 real books and the coupons `SAVE100` (minimum order Rs. 400) and `WELCOME50`
on the first start (when there are no categories yet). Titles, authors, ISBNs and publishers come from Open Library; prices,
stock and sales figures are invented. `book.cover_url` and `author.photo_url` hold Open Library image URLs
(`covers.openlibrary.org/b/isbn/<isbn>-L.jpg` and `/a/olid/<author id>-M.jpg`, both with `?default=false` so a missing image
is a 404 and the UI shows its fallback). To reseed an existing database, drop and recreate it. Nothing is members-only in the seed data. The first admin is created
at startup from `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD`, not by a migration.

## 6. Setup and checks

```
psql -U postgres -c "CREATE DATABASE bookworm;"
```

Start the backend from `backend/`; Flyway applies V1 to V6. To list what was applied:

```
psql -U postgres -d bookworm -c "select version, description, success from flyway_schema_history order by installed_rank;"
```

## 7. Known limits

- No foreign key from `orders.coupon_code` to `coupon`, by design (see above).
- Address state, PIN and phone rules live in the API (`@IndianState` and patterns), so a row written by hand can break
  them.
- `new_book_request.author` is free text; it is not linked to the `author` table.
- No soft delete and no delete endpoints.
