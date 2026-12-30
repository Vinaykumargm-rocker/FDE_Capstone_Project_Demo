# Live API test results (PostgreSQL)

Executed 2026-12-29 19:28 against the running application with PostgreSQL 18.7 (http://localhost:8080). The script registers a user, browses, builds a cart, applies a coupon, places an order, rejects an invalid card, pays, checks recommendations / Buy It Again / history, cancels with refund, and confirms a second cancel is rejected.

```text
POST   /api/auth/register                 -> 201
POST   /api/auth/login                    -> 401
GET    /api/categories                    -> 200
GET    /api/books?category=Self-help&sort=price_asc -> 200
   Self-help books: 4, cheapest = Mindful Mornings Rs.99.00, delivery by 2026-12-30
GET    /api/books/4                       -> 200
GET    /api/books/4/related               -> 200
   related: 4
GET    /api/cart                          -> 401
POST   /api/cart/items                    -> 201
POST   /api/cart/items                    -> 201
   cart subtotal=546.00 tax=65.52 delivery=0.00 total=611.52
GET    /api/cart?couponCode=SAVE100       -> 200
   preview with SAVE100: discount=100.00 total=511.52
POST   /api/addresses                     -> 201
POST   /api/orders                        -> 201
   order #3 status=PENDING_PAYMENT total=511.52
POST   /api/orders/3/payments             -> 400
POST   /api/orders/3/payments             -> 200
   payment: 'Your purchase of the following reads is successful' status=SUCCESS order=CONFIRMED pointsEarned=5
GET    /api/users/me                      -> 200
   giftPoints=5
GET    /api/books/recommended             -> 200
   recommended: 3 books, first = The Path to Success
POST   /api/orders/3/buy-again            -> 200
GET    /api/orders                        -> 200
   order history: 1 order(s)
POST   /api/orders/3/cancel               -> 200
   cancel: status=CANCELLED
GET    /api/users/me                      -> 200
   giftPoints after cancel=0
POST   /api/orders/3/cancel               -> 409
```

Database check after a run (psql): the order row is `CANCELLED` with `paid_at` and `cancelled_at` set, and the payment row is `REFUNDED` with only the masked card (`**** **** **** 1111`) stored.


## Re-run after hardening (Flyway + mock gateway)

Fresh PostgreSQL 18 database: Flyway applied V1, Hibernate validation passed, and the live end-to-end script (register, browse, cart, coupon, order, payment, recommendations, buy-again, cancel/refund, repeat-cancel 409) passed. Automated: `mvn verify` -> 20 tests, 0 failures (5 unit, 15 integration), about 70% instruction coverage.
