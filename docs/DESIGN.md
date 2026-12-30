# Design: data model and wireframe traceability

## ER diagram

Schema source of truth: the Flyway scripts in [`db/migration`](../src/main/resources/db/migration) (`V1__init.sql`, then
`V2__optimistic_locking.sql`, which adds `version` columns to `users` and `orders`). A released migration is never edited;
changes go in a new `V<n>` file. Hibernate only validates the schema (`ddl-auto=validate`).

```mermaid
erDiagram
    USERS ||--o{ ADDRESS : has
    USERS ||--o{ CART_ITEM : keeps
    USERS ||--o{ WISHLIST_ITEM : saves
    USERS ||--o{ REVIEW : writes
    USERS ||--o{ ORDERS : places
    AUTHOR ||--o{ BOOK : writes
    BOOK }o--o{ CATEGORY : "book_categories"
    BOOK ||--o{ CART_ITEM : in
    BOOK ||--o{ WISHLIST_ITEM : in
    BOOK ||--o{ REVIEW : receives
    BOOK ||--o{ ORDER_ITEM : sold_as
    ORDERS ||--|{ ORDER_ITEM : contains
    ORDERS ||--o| PAYMENT : paid_by

    USERS { bigint id PK
            string email UK
            string password_hash
            int gift_points }
    BOOK { bigint id PK
           string title
           numeric price
           int stock
           bigint version "optimistic lock" }
    ORDERS { bigint id PK
             string status "PENDING_PAYMENT, CONFIRMED, CANCELLED"
             numeric total
             timestamp paid_at }
    PAYMENT { bigint id PK
              string method "CREDIT_CARD, DEBIT_CARD, UPI, WALLET"
              string status "SUCCESS, REFUNDED"
              string payment_reference
              string refund_reference }
    COUPON { bigint id PK
             string code UK
             numeric discount_amount
             numeric min_order_value }
```

`COUPON` is looked up by code when an order is priced and the code is copied onto `ORDERS.coupon_code`, so there is no
foreign key. `ORDER_ITEM` keeps a title and unit-price snapshot so history survives catalogue edits.

## Architecture slide (slide 4) to code

| Slide 4 area | Code |
|---|---|
| Member | `AuthController`, `AuthService`, `JwtService`, `User`, `Address*` |
| Catalog | `BookController`, `BookService`, `Book`, `Author`, `Category`, `Review` |
| Store (cart, wishlist) | `CartController`, `CartService`, `WishlistController`, `PricingService` |
| Order | `OrderController`, `OrderService`, `PurchaseOrder`, `OrderItem` |
| Payment (gateway, refund, confirmation) | `PaymentService`, `payment/PaymentGateway` (+ `MockPaymentGateway`) |
| Shipping | `estimatedDelivery` (`Book.deliveryDays`) on every book and order line |

## Wireframe to API traceability

| Wireframe / requirement | UI route | API |
|---|---|---|
| Login / register | `/login` | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/users/me` |
| Catalogue: 20 categories | `/` | `GET /api/categories` |
| Catalogue: language, format, price filters, sort, search | `/` | `GET /api/books?category&language&format&minPrice&maxPrice&q&sort` |
| Recommended / Bestsellers / New Launches | `/`, `/cart` (slide 7) | `GET /api/books/recommended`, `/bestsellers`, `/new-launches` |
| Tentative delivery date on card | `/` | `estimatedDelivery` field |
| Product page: publisher, copies sold, rating | `/books/:id` | `GET /api/books/{id}` |
| About the writer | `/books/:id` | `GET /api/authors/{id}` |
| Reviews (1-5 stars, max 100 chars) | `/books/:id` | `GET/POST /api/books/{id}/reviews` (one per user, 409 on repeat) |
| Related Reads | `/books/:id` | `GET /api/books/{id}/related` |
| Wishlist | `/wishlist` | `GET /api/wishlist`, `POST/DELETE /api/wishlist/{bookId}` |
| Cart quantity stepper, remove | `/cart` | `POST /api/cart/items`, `PUT/DELETE /api/cart/items/{bookId}`, `DELETE /api/cart` |
| Grand Total: price, tax, delivery, coupon, gift points | `/cart` | `GET /api/cart?couponCode&redeemGiftPoints` |
| Delivery address | `/cart` | `GET/POST /api/addresses`, `PUT/DELETE /api/addresses/{id}` |
| Pay Now | `/cart` -> `/pay/:id` | `POST /api/orders` |
| Credit / Debit / UPI / Wallet payment | `/pay/:id` | `POST /api/orders/{id}/payments` (402 if the gateway declines) |
| Purchase confirmation message | `/confirmation/:id` | payment response `message` + `GET /api/orders/{id}` |
| My Orders, Buy It Again | `/orders` | `GET /api/orders`, `POST /api/orders/{id}/buy-again` |
| Cancel within 48 h, refund | `/orders` | `POST /api/orders/{id}/cancel` (409 after 48 h) |

Extra endpoints added from the slides: `GET /api/brands` and the `brand` filter (slide 3 "Browse the brands"; a brand is
the book's publisher), and `GET /api/authors` for the "My Writers" page.

## Slide 4 coverage and limitations

| Area | Slide 4 item | Status |
|---|---|---|
| Member | Guest / registered users, login | Built (guests browse; cart and orders need login) |
| Member | Logout | Client-side only: the token is discarded, no server-side revocation |
| Member | Role and entitlement | **Not built** (no roles; every user is a customer) |
| Store | Create stores, catalogs, store policies | **Not built** (no admin APIs; catalogue is seeded) |
| Catalog | Browse by category and brand | Built |
| Catalog | Recommendations from order history | Built |
| Catalog | Browse by entitlement | **Not built** (needs roles) |
| Catalog | Up-sell and cross-sell products | **Not built** ("Related Reads" is the nearest feature) |
| Order | Create order, checkout, confirm, cancel, history | Built |
| Order | Gift points, coupons | Built |
| Order | Modify order, return order | **Not built yet** - specified in `docs/openapi.yaml`, awaiting review |
| Payment | Gateway processing, refund, confirmation, gift and wallet | Built (mock gateway; refund on cancel and on failure after charge) |
| Shipping | Approximate delivery time | Built (flat delivery charge; no rate calculation) |
| Shipping | Shipment status, return shipment | **Not built yet** - specified in `docs/openapi.yaml`, awaiting review |
