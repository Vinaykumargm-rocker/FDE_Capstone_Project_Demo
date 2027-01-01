# API documentation

The contract is [`openapi.yaml`](openapi.yaml): 54 operations, hand-written before the code. This page explains how to
use it and groups the endpoints; the YAML has every field, limit and status code. Related:
[ARCHITECTURE](ARCHITECTURE.md), [SECURITY](SECURITY.md), [TESTING](TESTING.md).

## 1. Ways to use the API

| Way | How |
|---|---|
| Swagger UI | Start the backend, open `http://localhost:8080/swagger-ui.html`, press Authorize and paste a token |
| Postman | Import [`bookworm.postman_collection.json`](bookworm.postman_collection.json); folder 9 covers book requests |
| curl | See the examples in section 5 |
| Generated spec | `GET /v3/api-docs.yaml` on the running app (used for the drift check, see [TESTING](TESTING.md)) |

![Swagger UI](screenshots/swagger-ui.png)

## 2. Conventions

- Base URL `http://localhost:8080`, JSON bodies, UTF-8.
- **Auth:** `Authorization: Bearer <jwt>`. The token comes from `POST /api/auth/register` or `/login` and lasts 120 minutes.
- **Access levels:** *Public* (no token), *Signed in* (any valid token), *Admin* (role `ADMIN`).
- **Money** is a decimal in rupees with two places. **Dates** are ISO-8601; timestamps are UTC.
- **Paging:** `GET /api/books` takes `page` and `size` and returns a page object.
- **Errors** are RFC 7807 problem documents (`application/problem+json`), for example:

```json
{ "type": "about:blank", "title": "Bad Request", "status": 400, "detail": "Validation failed",
  "errors": { "pinCode": "pinCode must be 6 digits and cannot start with 0" } }
```

| Status | When |
|---|---|
| 400 | Validation failed (field limits, bad ISBN, bad state or PIN, unknown `sort`, `minPrice` above `maxPrice`) |
| 401 | No token, bad token, or wrong login |
| 402 | The payment gateway declined the payment; the order stays `PENDING_PAYMENT` |
| 403 | Signed in but not an admin on `/api/admin/**` |
| 404 | Not found, or not visible to this caller (another customer's order, a members-only book for a guest) |
| 409 | Business conflict: repeated review, duplicate category name, order not modifiable, cancel window passed, stale version, already refunded |
| 500 | Unexpected error; the message is generic and details stay in the server log |

## 3. Endpoint groups

### Authentication
| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Password 8 to 72 characters, a letter and a digit; returns a token |
| POST | `/api/auth/login` | Public | 401 with a generic message on failure |
| GET | `/api/users/me` | Signed in | Name, email, gift points and `role` (the UI uses `role` to pick the admin or the shop screens) |

### Catalogue
| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/categories`, `/api/brands` | Public | Guests do not see members-only categories |
| GET | `/api/books` | Public | `category`, `brand`, `language`, `format`, `minPrice`, `maxPrice`, `q`, `sort`, `page`, `size` |
| GET | `/api/books/{id}` | Public | Includes `estimatedDelivery` |
| GET | `/api/books/{id}/related`, `/cross-sell`, `/up-sell` | Public | At most 6 each |
| GET | `/api/books/bestsellers`, `/new-launches` | Public | |
| GET | `/api/books/recommended` | Signed in | From the caller's order history |
| GET, POST | `/api/books/{id}/reviews` | Public, Signed in | One review per user (409) |
| GET | `/api/authors`, `/api/authors/{id}` | Public | |
| GET | `/api/store` | Public | Read-only store policies |

### Cart, wishlist, addresses
| Method | Path | Notes |
|---|---|---|
| GET, DELETE | `/api/cart` | `couponCode` and `redeemGiftPoints` on GET return the Grand Total |
| POST | `/api/cart/items` | `{bookId, quantity}` |
| PUT, DELETE | `/api/cart/items/{bookId}` | |
| GET | `/api/wishlist` | |
| POST, DELETE | `/api/wishlist/{bookId}` | |
| GET, POST | `/api/addresses` | |
| PUT, DELETE | `/api/addresses/{id}` | |
| GET | `/api/addresses/states` | The 36 allowed states and union territories (signed in) |

### Orders and payment
| Method | Path | Notes |
|---|---|---|
| POST | `/api/orders` | Creates a `PENDING_PAYMENT` order from the cart |
| GET | `/api/orders`, `/api/orders/{id}` | Own orders only |
| PUT | `/api/orders/{id}` | Modify while unpaid (400, 404, 409) |
| POST | `/api/orders/{id}/payments` | `method` plus card, UPI or wallet fields; 402 when declined |
| POST | `/api/orders/{id}/cancel` | Within 48 hours of payment; 409 otherwise |
| POST | `/api/orders/{id}/buy-again` | Puts the lines back in the cart |

Test instruments for the mock gateway: card `4111 1111 1111 1111`, any 3-digit CVV, future expiry `MM/yyyy`. Declined:
cards ending `0002`, `9995`, `0069`, `0119`; UPI ids starting `fail@`; wallet payments above Rs. 10,000.

### Shipping and returns
| Method | Path | Notes |
|---|---|---|
| GET | `/api/orders/{id}/shipments` | Read-only; there is no endpoint to change a status |
| GET, POST | `/api/orders/{id}/returns` | Delivered physical books, 7-day window from delivery |
| POST | `/api/orders/{id}/returns/{returnId}/retry-refund` | Only for `REFUND_FAILED` |

### Book requests (customer)
| Method | Path | Notes |
|---|---|---|
| POST | `/api/book-requests` | `{title, author, isbn}` (all required); 400 for a missing ISBN or a bad ISBN checksum; `verified` shows the Open Library result |
| GET | `/api/book-requests`, `/api/book-requests/{id}` | Own requests only; 404 for someone else's |

### Admin (role `ADMIN`; 401 without a token, 403 for a customer)
| Method | Path | Notes |
|---|---|---|
| GET | `/api/admin/books` | Every book with stock, delivery days and category ids, sorted by title |
| POST, PUT | `/api/admin/books`, `/api/admin/books/{id}` | PUT answers 409 on a stale version |
| POST, PUT | `/api/admin/authors`, `/api/admin/authors/{id}` | |
| POST, PUT | `/api/admin/categories`, `/api/admin/categories/{id}` | 409 for a duplicate name |
| GET | `/api/admin/book-requests` | Optional `?status=` filter |
| PUT | `/api/admin/book-requests/{id}` | `{status, adminNote}`; 409 on a stale version |

There are no delete operations in the API, by design.

## 4. Keeping the contract honest

1. Change `openapi.yaml` first, then the schema, code, tests and UI.
2. `python scripts/check-spec.py docs/openapi.yaml` finds unresolved `$ref`s and duplicate operation ids.
3. With the app running, export `/v3/api-docs.yaml` to `backend/target/openapi.generated.yaml` and run the script with
   both files; it lists operations, operation ids and schema fields that differ.
4. The last check found no differences (54 operations on both sides).

## 5. Examples

```
# Register and keep the token
curl -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"name":"Asha","email":"asha@example.com","password":"password123"}'

# Browse
curl "localhost:8080/api/books?category=Self-help&sort=price_asc"

# Ask for a book (customer)
curl -X POST localhost:8080/api/book-requests -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"title":"The Pragmatic Programmer","author":"Andrew Hunt","isbn":"9780135957059"}'

# Admin: list requests waiting for a decision
curl "localhost:8080/api/admin/book-requests?status=SUBMITTED" -H "Authorization: Bearer $ADMIN_TOKEN"
```
