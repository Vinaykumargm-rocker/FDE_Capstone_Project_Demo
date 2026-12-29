# How IBM Bob was used

This document records how the agentic IDE (IBM Bob, Agent mode) was used to design and build the backend, in the
order the work happened. It is submitted in place of a recorded video walkthrough.

## 1. Understanding the brief
- Bob read the capstone PowerPoint (`office_read`): objective, customer journey (slide 3), technology components
  (slide 11) and the nine-step workflow (slide 12).
- It spotted a mismatch to resolve: Step 4 mentions "MySQL/H2" while slide 11 mandates PostgreSQL. **Decision:** PostgreSQL
  for the app, H2 only for automated tests.
- Bob checked the local environment (Java 21, Maven 3.9.9, Git present; PostgreSQL missing). Docker is not required by the
  slides, so the app runs directly on a local PostgreSQL install.

## 2. Wireframe analysis (Step 1)
Bob extracted the wireframe images from the PPT and read each one:

| Wireframe | What was derived |
|---|---|
| Architecture diagram | Bounded areas: Member, Catalog, Order, Payment, Shipping, Store |
| Catalogue ("Book Worm") | 20 categories; filters for language, format, price range; sort; Recommended / Bestsellers / New Launches; book card with tentative delivery date |
| Product page | Publisher, copies sold, rating, About the writer, reviews (max 100 chars, 1-5 stars), Related Reads, wishlist |
| Cart + address | Quantity stepper, saved address, Grand Total (price, tax, delivery, coupon, discount, total) |
| Payment | Credit card / Debit card / UPI / Wallet tabs; card number, name, CVV, expiry MM/yyyy |
| Confirmation | Success message listing purchased books and delivery dates |

Entities identified: User (gift points), Category, Author, Book, Review, WishlistItem, CartItem, Address, Coupon,
PurchaseOrder, OrderItem, Payment.

## 3. Design decisions made with Bob
- Layered architecture (controller -> service -> repository), DTO records so entities are never exposed.
- JWT stateless authentication with BCrypt password hashing; catalogue endpoints are public, everything else needs a token.
- All price rules live in one `PricingService`, so the cart preview and the order total can never disagree.
- Orders are created from the cart as `PENDING_PAYMENT` and only become `CONFIRMED` after payment; stock, gift points and
  cart clearing happen in one transaction at payment time.
- 48-hour cancellation is measured from the payment time and triggers refund, stock restore and points adjustment.
- Card data is validated (Luhn, CVV, expiry) but never stored.
- Errors use RFC 7807 `ProblemDetail`; validation errors list every invalid field.

## 4. Generated and reviewed artefacts
- OpenAPI contract: `docs/openapi.yaml` (exported from the running application and checked against the wireframes).
- Spring Boot project: 12 entities, 11 repositories, 8 services, 6 controllers, security, error handling, data seeder.
- Tests (Bob wrote them, then ran `mvn test`): 5 unit + 11 integration tests, all passing.

## 5. Verification loop
1. `mvn compile` after the first generation - clean.
2. `mvn test` - full customer journey passes on H2.
3. Run against PostgreSQL and exercise the endpoints with real HTTP calls (results in `docs/api-test-results.md`).

## 6. UI (vibe coding with Bob)
Slide 11 lists "AI augmentation on UI: vibe coding with IBM Bob", so Bob also generated a React + Vite front end
(`frontend/`) directly from the wireframes and the OpenAPI contract: catalogue, product page, cart + address,
payment, confirmation, orders and wishlist. Verification: `npm run build` succeeds, and the running dev server was
checked with headless-browser screenshots. This caught a real layout bug (the results column overflowed because the
CSS grid column had no `min-width: 0`), which Bob fixed and re-checked.

## 7. Hardening pass (second session)
After the first working version I asked Bob to audit its own work against the brief and harden the existing features
without adding new customer features. Bob produced a gap list, and I chose what to build.

| Prompt (summary) | What Bob did | Evidence |
|---|---|---|
| "Audit what you built for gaps" | Listed missing validation limits, duplicate reviews, un-escaped `LIKE` search, a mock payment with no failure paths, no migrations, no CI | gap list, then the items below |
| "Make payment pluggable, with declines and refunds, no real keys" (I picked this option over a real gateway) | `payment/PaymentGateway` interface + `MockPaymentGateway` (declined cards, `fail@` UPI, wallet limit, `mock_rfd_` refund ids); `PaymentDeclinedException` -> HTTP 402; refund id stored on `Payment` | `declinedCardReturns402_andOrderStaysPending`, `cancelStoresGatewayRefundReference` |
| "Tighten input validation" | Password 8-72 chars with letter + digit, max lengths on every text field, search parameter checks, sort whitelist, `%`/`_` escaped in search, one review per user (409) | `inputValidationRejectsBadRegistrationAndSearch`, `duplicateReviewIsRejected` |
| "Stop relying on `ddl-auto=update`" | Generated the DDL from the entities, reviewed it, saved it as Flyway `V1__init.sql`, switched to `ddl-auto=validate`, added `@Version` to `Book` | app started on a fresh PostgreSQL database: Flyway migrated, Hibernate validation passed |
| "Add CI and coverage" | `.github/workflows/ci.yml` (`mvn verify` + `npm run build`), JaCoCo report | `mvn verify`: 16 tests pass, about 70% instruction coverage |
| "Wireframe slide 7 shows recommendations on the cart page" | Added "Recommended for You" to the cart page, using the existing endpoint | `frontend/src/pages/Cart.jsx` |
| "Validate in the browser too" | Address, card, CVV, expiry and UPI checks mirror the server rules; Payment page lists the demo test cards | `npm run build` passes |

## 8. Problems Bob found by running things
These were found by executing the app, not by reading code.

1. **Installer stalled.** An unattended `winget` PostgreSQL install waited forever on a UAC prompt. Bob stopped, told me, and
   we used a portable PostgreSQL build instead.
2. **Database mismatch in the brief.** Step 4 says MySQL/H2, slide 11 says PostgreSQL (decision in section 1).
3. **`/v3/api-docs.yaml` returned 401.** The live run exposed that the OpenAPI export path was not on the security allow-list.
4. **Layout overflow.** A headless-browser screenshot showed the results column overflowing; the fix was `min-width: 0` on
   the CSS grid column, re-checked with a new screenshot.
5. **Generated-password log line.** Spring Security printed a default password because JWT auth replaced the user store;
   `UserDetailsServiceAutoConfiguration` is now excluded.

## 9. What I (the developer) did and decided
- Chose scope: payment gateway as an abstraction with a mock (not a real gateway), Docker skipped (not in the slides and
  not verifiable on my machine), admin features left out (not in the wireframes).
- Provided the PostgreSQL binaries, reviewed the generated code and the wireframe interpretation, set the black page background to
  match the wireframe.
- Creating the GitHub repository, pull request and submission.

## 10. Known limitations (deliberately not built)
No login rate limiting; coupons are reusable; pending orders never expire and do not reserve stock; "My Writers" nav item
from the wireframe is not implemented; payments use a mock gateway.
