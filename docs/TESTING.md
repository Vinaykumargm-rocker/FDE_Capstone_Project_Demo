# Testing

How Book Worm is tested, how to run it, what the tests do not prove, and the input pack for the external ICA test
generator. Related: [ARCHITECTURE](ARCHITECTURE.md), [API-DOCUMENTATION](API-DOCUMENTATION.md).

## 1. How to run

| Goal | Command |
|---|---|
| Everything, as CI does | `powershell -File scripts/verify.ps1` (backend `verify` plus the UI build) |
| Backend only | `cd backend` then `./mvnw -B verify` (on Windows `mvnw.cmd`) |
| UI build | `cd frontend` then `npm ci` and `npm run build` |
| Spec check | `python scripts/check-spec.py docs/openapi.yaml` (needs `pip install pyyaml`) |
| Spec versus running app | See section 6 |

The tests need no database and no `JWT_SECRET`: the `test` profile uses in-memory H2 and its own throwaway secret.
`verify.ps1` moves `backend/local.properties` aside while the tests run, so a local secret cannot hide a missing-secret
problem, and puts it back afterwards. The JaCoCo report is `backend/target/site/jacoco/index.html`.

## 2. Test suite

Last full run: **62 tests, 0 failures, 0 errors**; UI build passed; about 82% instruction coverage (JaCoCo).

| Class | Tests | What it covers |
|---|---|---|
| `service/PricingServiceTest` | 5 | Unit tests: tax, delivery charge and free-delivery threshold, coupon, gift points |
| `controller/StoreApiIntegrationTest` | 16 | Register, cart, order, payment, declined payment, cancel and refund, the 48-hour rule, search and filters, recommendations, Buy It Again, wishlist, reviews, validation and auth errors |
| `controller/ShippingAndReturnsIntegrationTest` | 15 | Modify order, a modify racing a payment, two simultaneous payments charge once, shipments (ebook-only and mixed), cancel rules, return window and rules, refund maths (delivery excluded, partial returns, rounding), points never below 0, failed-refund retry, two simultaneous returns, mock carrier off by default |
| `controller/AdminAndCatalogueIntegrationTest` | 10 | 401, 403 and 201 on `/api/admin/**`, admin bootstrap, catalogue maintenance, admin book list and author edit, members-only hiding, cross-sell, up-sell, `/api/store` |
| `controller/AddressValidationIntegrationTest` | 5 | The 36 states, PIN and phone rules |
| `controller/BookRequestIntegrationTest` | 8 | ISBN checksum, verified, unverified and lookup-failed requests, own requests only, admin review, 403 for customers (Open Library is mocked) |
| `lookup/OpenLibraryBookLookupTest` | 3 | The real HTTP client against a local fake server: redirect, 404, 500 and unreachable |

All integration tests extend `ApiTestSupport` (MockMvc, helpers to register users, make an admin and pay). `BookLookup`
is a `@MockBean` there, so no test calls the internet.

## 3. Rules the tests must keep proving

- The customer is charged once per order, even with two simultaneous payments (this test was shown to fail when the row
  lock was removed).
- Stock is never negative; one payment row per order.
- Refunds exclude the delivery charge and never exceed what was paid; restock and points are settled once.
- A guest never sees members-only categories or books; a customer gets 403 on every admin endpoint.
- A failed Open Library lookup never blocks a book request.

## 4. What the tests do not prove

| Gap | Why it matters |
|---|---|
| H2 instead of PostgreSQL, Flyway off | The SQL migrations are not run by the tests. Entities declare the same checks so the tests see them, but a migration typo would only show on PostgreSQL. A manual run on PostgreSQL applied V5 and V6 and the flows worked |
| MockMvc has no servlet error dispatch | 401 and 403 produced by Spring Security must also be checked against the running app; this was done by hand |
| Open Library | The client was tested only against a fake server; the real site was not reachable from the development PC |
| Admin UI | Built and compiled, but not clicked through in a browser; there are no automated UI tests |
| Real carrier and payment provider | Both are mocks |
| Load and rate limits | Not tested; there is no rate limiting |

## 5. Adding a test

1. Put the test next to the feature, extend `ApiTestSupport`, and use the helpers instead of raw SQL.
2. Cover the 401, 403, 404 and 409 paths as well as the happy path.
3. A change to security or error statuses also needs a check against the running app.
4. For a concurrency rule, prove the test can fail: remove the guard, see it fail, put it back.

## 6. Spec drift check

```
# 1. start the backend (from backend/), then export the generated spec to a git-ignored path
curl http://localhost:8080/v3/api-docs.yaml -o backend/target/openapi.generated.yaml
# 2. compare operations, operation ids and schema fields with the hand-written contract
python scripts/check-spec.py docs/openapi.yaml backend/target/openapi.generated.yaml
```

The hand-written file is the contract; if the script reports a difference, fix the code or deliberately update the
contract, and never overwrite `docs/openapi.yaml` with the export.

## 7. Input pack for the ICA test generator (slide 11)

IBM Bob cannot run the ICA agent and nobody has run it, so **no ICA output is in this repository**. The tests above were
written by Bob inside the IDE. This section only prepares the input so the owner can run the generator and compare.

| Input | Value |
|---|---|
| OpenAPI spec (source of truth) | `docs/openapi.yaml` |
| Spec exported from the running code | `backend/target/openapi.generated.yaml` (section 6) |
| Auth | `POST /api/auth/register` returns a JWT; send `Authorization: Bearer <jwt>` |
| Admin account | Start the app with `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD`, then log in |
| Shipments and returns | `APP_SHIPPING_MOCK_CARRIER_ENABLED=true`, `APP_SHIPPING_MOCK_CARRIER_TICK_MS=3000` |
| Test card | `4111 1111 1111 1111`, any future expiry, any 3-digit CVV |

Prompt to paste:

```text
Generate API test cases for the Book Worm REST API described by docs/openapi.yaml.
For every operation cover: the happy path, each documented 4xx response, field validation limits from the
schemas, authentication (no token, wrong role) and the business rules written in the operation descriptions.
Group the cases by tag (Authentication, Catalogue, Cart, Orders & Payment, Shipping & Returns, Store, Book requests, Admin).
Pay particular attention to: order modification only while PENDING_PAYMENT, the 48-hour cancellation window,
the 7-day return window counted from delivery, partial and repeated returns, refunds excluding the delivery
charge, members-only categories being hidden from guests, ISBN checksum on book requests, and /api/admin/**
answering 401 / 403 / 2xx.
Output: a table with id, endpoint, preconditions, request, expected status and expected body checks.
```

After running it: save the output next to this file (for example `docs/ica-generated-cases.md`), compare it with the
existing tests, add any missing case, and record in `AI_USAGE.md` what the agent produced and what was kept.
