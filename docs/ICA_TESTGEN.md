# Input pack for the API test-case generator (slide 11, "ICA Agent")

IBM Bob cannot run the ICA agent, and nobody has run it yet, so **no ICA output is included in this repository**. The
tests in `src/test/java` were written by Bob inside the IDE. This page only prepares the input so the owner can run
the generator in a few minutes and compare its output with the existing tests.

## What to give the agent

| Input | Path / value |
| --- | --- |
| OpenAPI spec (hand-written, source of truth) | `docs/openapi.yaml` |
| Spec exported from the running code (for diffing) | `docs/openapi.generated.yaml` |
| Auth | `POST /api/auth/register` returns a JWT; send it as `Authorization: Bearer <jwt>` |
| Admin account | start the app with `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD` set, then log in with them |
| Shipments and returns need the mock carrier | `APP_SHIPPING_MOCK_CARRIER_ENABLED=true`, `APP_SHIPPING_MOCK_CARRIER_TICK_MS=3000` |
| Test card (mock gateway) | `4111 1111 1111 1111`, any future expiry, any 3-digit CVV |

## Prompt to paste

```text
Generate API test cases for the Book Worm REST API described by docs/openapi.yaml.
For every operation cover: the happy path, each documented 4xx response, field validation limits from the
schemas, authentication (no token, wrong role) and the business rules written in the operation descriptions.
Group the cases by tag (Auth, Catalogue, Cart, Orders, Payments, Shipping, Returns, Store, Admin).
Pay particular attention to: order modification only while PENDING_PAYMENT, the 48-hour cancellation window,
the 7-day return window counted from delivery, partial and repeated returns, refunds excluding the delivery
charge, members-only categories being hidden from guests, and /api/admin/** answering 401 / 403 / 2xx.
Output: a table with id, endpoint, preconditions, request, expected status and expected body checks.
```

## After running it

1. Save the generated cases next to this file (for example `docs/ica-generated-cases.md`).
2. Compare them with the existing tests (`ShippingAndReturnsIntegrationTest`, `AdminAndCatalogueIntegrationTest`,
   `StoreApiIntegrationTest`) and add any missing case.
3. Say in `AI_USAGE.md` what the agent produced and what was kept. Until then the document states that it was not run.
