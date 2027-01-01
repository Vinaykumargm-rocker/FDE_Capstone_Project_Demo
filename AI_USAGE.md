# How IBM Bob was used

This document records how the agentic IDE (IBM Bob, Agent mode) was used to design and build the backend, in the
order the work happened. It accompanies the recorded video walkthrough.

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
- OpenAPI contract: `docs/openapi.yaml`. **Honest note on order of work:** slide 12 says "spec, then code". For the first
  version I built the code from the wireframes and exported the spec from the running app afterwards, so that part was
  code-first. From the review round (section 11) onward, new endpoints are written into `docs/openapi.yaml` first, reviewed,
  and only then implemented.
- Spring Boot project: 12 entities, 11 repositories, 8 services, 6 controllers, security, error handling, data seeder.
- Tests (Bob wrote them, then ran `mvn verify`): 5 unit + 15 integration tests, all passing.
- Test generation: the tests were written by Bob inside the IDE. I have **not** run the separate "ICA agent / API test
  case generator" that slide 11 mentions, so no output from it is claimed here.

## 5. Verification loop
1. `mvn compile` after the first generation - clean.
2. `mvn test` - full customer journey passes on H2.
3. Run against PostgreSQL and exercise the endpoints with real HTTP calls (the results file was removed later because it was stale, see section 16).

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
  not verifiable on my machine). I first left admin features out because the wireframes do not show them; they were added later
  (section 13).
- Provided the PostgreSQL binaries, reviewed the generated code and the wireframe interpretation, set the charcoal (#161616) page background to match the wireframe.
- Creating the GitHub repository, pull request and submission.

## 10. Known limitations (deliberately not built)
Slide 4 (architecture) lists more than the wireframes show. What is still **not** built (section 13 built the rest):
- **Member:** logout is client-side only (the JWT is discarded; there is no server-side revocation). Entitlement is only
  guest versus logged-in; there are no per-member plans.
- **Store:** no "create store" call, because Book Worm is one store. Store policies are published read-only
  (`GET /api/store`) and cannot be edited at run time. There is no admin web UI (the admin API is used via Swagger/Postman).
- **Shipping:** real carrier integration and shipping-rate calculation. (Delivery estimate exists; shipment and return
  statuses are built, but only against a mock carrier - see section 12.)
- Also: no login rate limiting; coupons are reusable; pending orders never expire and do not reserve stock; payments use
  a mock gateway; book covers were generated placeholders until section 17.

I earlier said admin features were "not in the wireframes". That was true of the wireframes but wrong against slide 4,
which lists them. Modify order, return order and shipments were then specified in `docs/openapi.yaml` first, approved with
changes, and built (section 12); roles, the admin API, entitlement, cross-sell and up-sell followed (section 13).

## 11. Review round (third session)
An external review checklist was pasted into Bob. Bob checked each claim against the slides and the code before acting:
- Confirmed by reading slide 4 as an image: the architecture gaps above are real.
- **Gift-point double spend:** sequential reuse was already blocked by a balance check at payment time, but two
  simultaneous payments could both pass it. Fixed with an optimistic-lock `@Version` on `User` and `PurchaseOrder` (Flyway
  `V2__optimistic_locking.sql`; V1 untouched).
- **Charged card, then failure:** if anything failed after the gateway charge (for example the last copy was taken), the
  customer stayed charged. `PaymentService` now refunds through the gateway and logs a "MANUAL ACTION NEEDED" line if the
  refund itself fails.
- Three tests prove it. My first versions of the two concurrency tests passed for the wrong reason: MockMvc runs on the
  test thread inside the payment transaction, so the "concurrent" write never conflicted. Bob noticed the 200 status where
  409 was expected and moved the interfering write to a separate thread.
- **JWT secret:** no default value in `application.properties`. The app refuses to start without `JWT_SECRET` (or a
  git-ignored `local.properties`); the test profile has its own throwaway secret.
- **Added from the wireframes/slides:** brands filter (`GET /api/brands`, `brand` parameter), "My Writers" page
  (`GET /api/authors`), breadcrumbs, author photo or initials avatar, "Use Saved Address", charcoal `#161616` background,
  Maven wrapper (`./mvnw`).
- Not done by Bob: pushing, opening the PR, giving the manager access, recording the video.

## 12. Modify order, returns and shipments (spec first)
Slide 12 says to write the spec before the code. For this feature Bob did exactly that:
1. **Spec first.** Bob hand-wrote the new operations and schemas in `docs/openapi.yaml` (`PUT /api/orders/{id}`,
   shipments, returns, retry-refund) and stopped. I reviewed it and approved it with nine changes (below). Only then was
   any Java written. A small script checks the spec for unresolved `$ref`s and duplicate operation ids.
2. **My changes to the spec**, each one built and tested:
   - refunds exclude the delivery charge; across partial returns the total never exceeds what was paid for the items and
     the last return takes the rounding remainder;
   - two simultaneous return requests must not return more copies than were bought (order row locked);
   - a failed refund leaves the return `REFUND_FAILED` and retryable; stock and gift points are never applied twice;
   - reversing earned gift points never makes the balance negative;
   - modifying an order while its payment is in progress: the charge is refunded and the modify wins (order version bump);
   - ebook-only orders have no shipment, mixed orders ship only the physical books, and the cancel rule is stated for both;
   - the 7-day return window starts at the delivery timestamp, and return status (in transit, received) shows in GET returns;
   - the README explains how a reviewer sets `JWT_SECRET` and enables the mock carrier; CI was checked.
3. **Implementation** (Flyway `V3__shipments_and_returns.sql`, V1/V2 untouched): `Shipment`, `OrderReturn`, `ReturnItem`,
   `ShipmentService`, `ReturnService`, `CarrierService`, `shipping/MockCarrier`, `OrderAssembler`, `ShippingController`.
   Customers can only read shipments; there is no endpoint that sets a shipment status. The mock carrier is **off by
   default** (`app.shipping.mock-carrier.enabled=false`).
4. **Tests** (`ShippingAndReturnsIntegrationTest`, 15 tests). The two race tests run the competing request on another
   thread: a modify during `gateway.charge(...)` (payment gets 409, the charge is refunded, the order keeps the modified
   lines) and two simultaneous returns of every copy (exactly one 201 and one 400). Bob also pulled the shared helpers of
   the old test class into `ApiTestSupport` so both classes share one Spring context.
5. **Checked against the spec afterwards.** The export from the running app (now written to the git-ignored `backend/target/openapi.generated.yaml`) was used. Bob compared
   paths, methods, operation ids and schema properties with the hand-written spec: they match, except that the app does
   not document the 400/404/409 responses (they are only in the hand-written spec) and `quantity` is not marked required
   in the export (a missing quantity is rejected anyway by `@Min(1)`).
6. **Live check on PostgreSQL** with the mock carrier on (3-second tick): V3 applied cleanly, an order was modified, paid,
   delivered by the carrier, one copy returned and refunded; an ebook return and an over-quantity return were refused.

Honest notes:
- The mock carrier is a stand-in. A real carrier would call `CarrierService.advance(...)`; no webhook or carrier API exists.
- Returns are auto-approved (there is no approval step). A RECEIVED return is normally seen as REFUNDED because the refund
  is attempted straight after receipt; `RECEIVED` is visible only while a refund has not been attempted yet (the return
  shipment shows `RETURN_RECEIVED` either way). `REFUND_FAILED` is the visible retryable state.
- The slide 11 "ICA" test-generator agent was not run; the tests were written by Bob in the IDE.

## 13. Roles, admin API, entitlement, cross-sell, up-sell (spec first again)
Bob wrote the new operations into `docs/openapi.yaml` first (no "APPROVED" marker: I did not review this spec before it was built), validated the
file with the same `$ref` / duplicate-operationId script, and only then wrote Flyway `V4__roles_and_entitlements.sql`,
the code and the tests. Decisions Bob made **without asking** (please review them):
- **Roles:** `CUSTOMER` (default) and `ADMIN`. `/api/admin/**` is ADMIN only (401 without a token, 403 for a customer).
  There are no default credentials: an admin exists only if `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD` are set at startup
  (the account is created, or an existing user with that email is promoted).
- **Store:** a single store. Instead of "create store", `GET /api/store` publishes the real policy values (tax, delivery,
  cancellation and return windows), read from the same constants and configuration the services use.
- **Catalogue admin:** create/rename categories, create authors, create/edit books (409 on a duplicate category name or an
  edit that races a purchase).
- **Entitlement:** `Category.membersOnly` (false for all seeded data). Guests do not see members-only categories, nor books
  that are only in such categories (404); any logged-in user does. A visible book still shows all its category names.
- **Cross-sell:** books bought together in confirmed orders (most often first), topped up to 6 with the same author's books.
  **Up-sell:** same category, pricier, rated at least as well; best rated, then cheapest; at most 6.
- **UI:** `/orders` now shows the shipment status and tracking number, "Return items", the returns list with a
  "Retry refund" button, and a "Modify order" form for unpaid orders; the product page has "Customers also bought" and
  "Upgrade your pick". There is no admin screen.
- **Tests:** `AdminAndCatalogueIntegrationTest` (9 tests: 401/403/201, the bootstrap, catalogue maintenance, members-only
  hiding, cross-sell, up-sell, store). One real bug was found by running them: a Hibernate 6 assertion error in the
  cross-sell query when a `join y.book b` followed an entity join; it was rewritten as an entity join.
- **Found only by the live check on PostgreSQL:** a customer calling /api/admin/** got 401 instead of 403 (MockMvc did not show
  it). Tomcat's error dispatch to /error was itself secured, so the 403 turned into 401. /error is now permitted.
- **ICA agent:** still not run. the input pack in `docs/TESTING.md` section 7 is only a pack (spec path, setup, a prompt) for the owner.

## 14. Bob project setup (added at the end)
The application was built with Bob's default modes and tools, **without** a project setup. Once everything worked, Bob
was asked to add the setup so the project can be demonstrated and reused: `AGENTS.md`, `.bob/rules`, `.bob/settings.json`
with a guard hook, `.bob/custom_modes.yaml`, `.bob/skills`, `.bob/agents`, `.bob/mcp.json`, `.bobignore` and `scripts/`
(section 16 lists what was later taken out of git). File formats and locations were checked against the Bob documentation.
- **Tested:** the guard hook was fed sample tool calls and blocked/allowed the right ones; `scripts/check-spec.py` and
  `scripts/prepush-check.ps1` were run on this repository.
- **Not tested:** that the Bob IDE picks up each skill, persona and mode (that needs a trusted workspace and a new
  task); `scripts/run-local.ps1` and `scripts/verify.ps1` were written from the commands already used by hand.
- **MCP:** no MCP server is configured. Bob looked for one worth having: the PostgreSQL server from the MCP project is
  archived and unmaintained, and a GitHub server needs a token that must not be committed.
- **The push:** the repository link and token are in the git-ignored `.env`. The publishing helper scripts (push, open PR,
  pre-push check) send the token as a one-off HTTP header, so it is never written to `.git/config`, the remote URL or the
  console, and they check `.gitignore` coverage and token-like strings in all history. They are now kept locally and are
  not in the repository (section 16).

## 15. Improvement round: addresses, payment concurrency, book requests
After the app was finished, the owner asked Bob for suggestions and to analyse which were worth doing. Bob recommended
three things, called two others optional or unsuitable, and a plan (`improvements-plan.md`, outside the repo) was agreed before any code.
- **Done:** (1) address validation, (2) concurrency hardening in payment, (3) a book-request feature with an admin page.
- **Not done, on purpose:** a real payment gateway (Razorpay test mode would work but replaces the wireframe's card
  form), and calling Bob Shell from the app as a customer chatbot. In `bob run` all tools are pre-approved, so
  customer text could trigger shell or file actions on the server; I could also not verify that Bob may be used as a
  customer-facing runtime. Bob suggested a rule-based flow instead, which is what the book-request feature is.
- **Spec first again** (`docs/openapi.yaml`), then Flyway V5 and V6, code and tests. The hand spec and the exported
  spec match (`scripts/check-spec.py`: 52 operations, 37 schemas).

Decisions Bob made **without asking** (please review them):
- **States:** 36 entries, the 28 states plus the 8 union territories. The list the owner pasted had only 28 (it was missing
  Delhi, Chandigarh, Puducherry, Jammu and Kashmir, Ladakh, Lakshadweep, Andaman and Nicobar, Dadra and Nagar Haveli and
  Daman and Diu). Capitals are not stored. `GET /api/addresses/states` feeds the UI dropdown. Addresses already stored
  with free text are untouched. PIN `[1-9]\d{5}`; phone `(+91)?[6-9]\d{9}`.
- **Not verified:** how Amazon or Flipkart validate addresses. Only general knowledge was used; nothing was looked up.
- **Payment lock:** `pay()` takes a `SELECT ... FOR UPDATE` on the order. A proof test (`twoConcurrentPayments...`) was
  run with the lock removed and it failed (charged twice), then passed with the lock. One old test (a modify racing a
  payment) asserted the old behaviour and was **rewritten**: the modify now waits and gets 409.
- **V5:** `check (stock >= 0)` and one payment row per order. The live database was checked for violating rows first (none).
  The same two rules are also on the entities because the H2 tests do not run Flyway.
- **Still true:** the gateway call runs inside the database transaction; stock is not reserved at order creation; unpaid
  orders do not expire.
- **Book requests:** ISBN optional at the time (made required in section 18); checksum checked (400 if wrong); Open Library lookup sets `verified`; a failed lookup
  never blocks the request. The lookup runs outside the database transaction. Statuses `SUBMITTED, APPROVED, REJECTED,
  ADDED`. Customers see only their own requests.
- **Admin UI:** one `/admin` page in the same React app, shown only to `ADMIN` users (the server is the real guard).
  At this point only book requests were on it; the catalogue tabs came in section 16.
- **Honest limit:** this computer cannot reach openlibrary.org (a plain PowerShell request also timed out), so the real
  site was **not** called. The live PostgreSQL run showed the "could not be reached" fallback working. The client was
  tested against a local fake server instead (redirect, 404, 500, unreachable). Run it on a machine with internet to see
  "verified" for ISBN 978-0-14-032872-1.
- **Tests:** 61 backend tests (including 3 for the Open Library client); `npm run build` passes. Live PostgreSQL run applied V5 and V6 and
  exercised states, book requests and admin review over HTTP. The admin page was **not** clicked through in a browser.

## 16. Admin separation, restructure and repository audit
The owner said the admin experience was "totally mess" (an admin manages books, authors and book requests, but also saw
the customer features), that too many files were committed, and asked for seven design documents and a `backend` folder.
Nothing from this round is committed yet; it is in the working tree on top of PR #1.

**Admin (spec first again, then code, test, UI)**
- `docs/openapi.yaml` gained `GET /api/admin/books` (every book with stock, delivery days and category ids) and
  `PUT /api/admin/authors/{id}`. Reason: the public endpoints hide stock and the author list had no edit. 54 operations now.
- The admin UI is one page `/admin` with four tabs: Books, Authors, Categories, Book requests (add and edit; **no delete**:
  orders keep snapshots, so a delete would break history).
- A user with role `ADMIN` is routed only to `/admin` and gets a separate top bar (no cart, orders, wishlist). A customer
  has no `/admin` route. **This is a UI rule only**: the server still lets an admin call customer endpoints. Bob did not
  change that without being asked.
- New test `adminListsEveryBookWithEditableFieldsAndEditsAnAuthor`. Last full run: 62 backend tests pass and the UI build
  passes. **The admin screens were not clicked through in a browser**; only the endpoints behind them are tested.
- Postman folder 8 gained "List all books" and "Edit author". While reading it Bob found that the six older request bodies in that folder had stray backslashes before every quote (invalid JSON); they were repaired. The collection was **not** run in Postman, only checked as JSON.

**Restructure**
- `pom.xml`, `mvnw`, `.mvn/` and `src/` moved into `backend/` with `git mv` (history is kept). `local.properties` now lives
  in `backend/` (the app imports `./local.properties` relative to the working directory). Scripts, the CI workflow, the
  Bob skills, rules, agents and the docs were updated for the new paths.

**Audit of what was committed (Bob's decisions, please review)**
- Removed: `docs/openapi.generated.yaml` (a generated copy that goes stale; the export now goes to the git-ignored
  `backend/target/openapi.generated.yaml`), `docs/api-test-results.md` (from the old 20-test run, so misleading),
  `docs/DESIGN.md` and `docs/ICA_TESTGEN.md` (their content moved into the new documents), `scripts/README.md`.
- Taken out of git but kept on disk (and added to `.gitignore`): `scripts/push-to-github.ps1`, `open-pr.ps1`,
  `prepush-check.ps1` and `.bob/skills/publish-to-github/`. Bob wrote them for the owner's publishing steps; they are not part of the app.
- The video script `WALKTHROUGH.md` moved out of the repository to the workspace folder.
- **Old commits still contain the removed files**: history was not rewritten, and a force push was not requested.
- Kept: `AGENTS.md` and `.bob/` (the Bob setup is a deliverable), `docs/openapi.yaml`, the Postman collection and the
  screenshots (now used by the new documents), CI.

**New documents** in `docs/`: `PRODUCT-REQUIREMENTS.md`, `DESIGN-SYSTEM.md`, `ARCHITECTURE.md`, `TESTING.md`,
`DATABASE-SCHEMA.md`, `API-DOCUMENTATION.md`, `SECURITY.md`. Bob wrote them from the code, the migrations and the test
results of this repository. They contain no measurements that were not made: the contrast figures in `DESIGN-SYSTEM.md`
were calculated by hand, and `SECURITY.md` is a review by reading, not a penetration test.

**Still not verified:** Open Library from this PC (only the fake-server test), the admin UI in a browser, and how
real shops validate addresses.

## 17. Real catalogue with covers and author photos (last enhancement)
The owner asked for images from the Google Books API for the books and their authors. Bob checked first and reported:
the seeded books and authors were fictional, so no service has real images for them; Google Books has no author photos;
and an unauthenticated Google Books call from this PC answered 429. The owner chose **Open Library instead of Google**
(reachable here, no key, covers and author photos) and a real catalogue.
- **What changed:** `DataSeeder` now seeds 16 real books by 14 real authors. Covers are
  `https://covers.openlibrary.org/b/isbn/<isbn>-L.jpg?default=false` and author photos
  `https://covers.openlibrary.org/a/olid/<id>-M.jpg?default=false`. The URLs are stored in the existing `cover_url` and
  `photo_url` columns, so there is no API change, no migration and no runtime call to Open Library for images: the browser
  loads them. `Cover.jsx` and `Avatar.jsx` fall back to the generated tile or initials if an image fails.
- **Checked by running:** every ISBN was looked up in Open Library (title and publisher match); all 16 covers and all 14 author
  photos returned real images (HTTP 200, `image/*`, larger than 2 KB) through the URLs the running API returns; the Hindi
  cover (Godaan) was looked at. Two lookup mistakes were caught: "Frank Herbert" first matched a different person with no photo,
  and Marie Kondo had no photo, so that book was replaced by Rich Dad Poor Dad. 62 backend tests and the UI build pass.
- **Decisions Bob made without asking:** which 16 books; descriptions and author bios written by Bob from general knowledge
  (short and factual, but not checked against a source); publishers as listed by Open Library for that ISBN; prices, stock,
  sales numbers and the 4.0 rating are invented; "The Power of Now" and "The Martian" are labelled EBOOK so the ebook-only
  order path can be demoed, although the cover is the print edition's.
- **Side effect:** the seed runs only on an empty database, so the existing `bookworm` database was dropped and recreated
  (test customers and book requests from earlier checks are gone).
- **Not verified:** how the images look in a browser (only the image bytes and the Hindi cover were inspected); the demo needs
  internet access, otherwise the placeholders show; Open Library could rate-limit many requests.
## 18. ISBN made mandatory on book requests (owner's request)

- **Request:** the owner asked for the ISBN field on "Request a Book" to be mandatory, with a hint underneath on how to find a
  real ISBN.
- **What Bob did (spec first):** `docs/openapi.yaml` now lists `isbn` as required; the DTO has `@NotBlank`, so a missing or blank
  ISBN is a 400 with `errors.isbn`; the service always checksum-validates and looks the ISBN up (the "no ISBN given" branch is
  gone); the form input is `required`, the label no longer says "(optional)", and a small help text says to look on the back
  cover or copyright page, or search the title on openlibrary.org or a bookseller's site.
- **Decision Bob made without asking:** the rule is enforced in the API, not only in the form, because a form-only check can
  be bypassed. This is a breaking change for any API client that sent no ISBN. The `isbn` column stays nullable, so existing
  rows without an ISBN stay valid (no migration).
- **Tests:** the test that accepted a request without an ISBN was replaced by one that expects 400 for a missing and a blank
  ISBN; the other seven book-request tests are unchanged.
- **Update to the section 15 limit:** later the same day openlibrary.org was reachable from this PC. Live requests through the
  running API with ISBN 9780140328721 came back verified ("Found in Open Library: Fantastic Mr. Fox"). The first lookup after a
  backend restart timed out once (3 s limit) and was saved as not verified, which is the designed fallback.

## 19. Books background on the payment screens (owner's request)

- **Request:** slides 9 and 10 of the brief show the payment screen and the purchase-success screen on an illustrated
  navy background of books; the owner asked for that background.
- **What Bob did:** the PPT has no stand-alone background image (it exists only inside the two wireframe screenshots, behind the
  cards), so Bob drew a similar SVG (`frontend/public/books-bg.svg`: navy base, orange, blue and yellow books, an open book,
  diamonds and squiggles). `App.jsx` adds a `books-bg` class to `<body>` on `/pay/*` and `/confirmation/*` only, and
  `styles.css` sets the image as a fixed, cover-sized background for that class.
- **Decision without asking:** an original SVG approximation, not the exact artwork from the slides; the open book is the
  roughest shape.
- **Checked:** `npm run build` passes; the SVG renders (headless Edge screenshot) and is served by the dev server. **Not
  checked:** the two screens in a browser with a real order (needs a logged-in customer).

## 20. User icon and a redesigned login page (owner's request)

- **Request:** use the round user icon from the wireframes instead of a "Login" link; it opens the login screen with email,
  password and an eye icon to show the password, and "New user? Register here" below, which reveals the register fields.
- **What Bob did first, and the correction:** Bob first built a popup over the current page. The owner said that was not what
  they meant and chose a separate full page at `/login` (asked with a multiple-choice question). The popup code was removed.
- **Final result:** the navbar shows the icon (a link to `/login`) when logged out; `pages/Login.jsx` is one card with Email and
  Password plus an eye toggle, and "New user? Register here" swaps in the Name field ("Already registered? Login" goes back). The
  old Login / Register tabs are gone. Pages that need a login and "Add to cart / wishlist" while logged out still go to `/login`
  and return to the page you wanted after logging in. The logged-in navbar (name, points, Logout) is unchanged. No API change.
- **Checked by running:** a headless Edge script (`puppeteer-core`, installed outside the repo, not committed) against the running
  UI and API; all 18 checks passed with no page errors: the icon, the page (no catalogue behind it), the eye toggle, the register
  fields, registering through the UI, a wrong-password error, `/cart` while logged out going to `/login` and back to `/cart` after
  login, and "Add to Cart" while logged out going to `/login`. The UI has no automated tests in the repo, so this is not part of
  `scripts/verify.ps1`. The test accounts it created were deleted from the local database afterwards.
- **Follow-up fix (found by the owner):** a logged-in user who opened /login still saw the login page. Login.jsx now redirects a
  logged-in user to the page they came from, or home. Checked in the same browser script: logged in + /login goes to home,
  logged out + /login still shows the form. Not tested: an admin opening /login; the admin-only routes have no /login, so the
  existing catch-all sends an admin to /admin.
## 21. UI aligned to the PPT wireframes (owner's request)

- **Request:** the live pages did not look like the wireframes in the PPT. Keep the features added beyond the wireframes, but make
  the catalogue, book detail, cart/checkout, payment, confirmation and navbar match the slides.
- **What Bob did:** re-read the five wireframe screenshots from the PPT and reworked the frontend only (no API, no migration):
  new Icons.jsx and Breadcrumbs.jsx, a rewritten styles.css (dark Carbon-style theme), and reworked Navbar, BookCard,
  Catalogue, BookDetail, Cart, Payment and Confirmation. Examples: flush category sidebar with a blue active bar, six
  labelled filter boxes, 3-column home sections of horizontal cards, a detail page with front and back cover, Related Reads,
  About the writer and a two-column review area, a one-page Shopping Cart + Address + Grand Total checkout, a centred payment
  card with vertical tabs, and a confirmation page showing each purchased book as a card.
- **Decisions without asking:** home sections show 3 books each (full list stays under "All Books"); Add to Cart / Wishlist on
  catalogue cards appear on hover or focus only; the min/max price inputs became five price-range buckets (the Publisher\r\n  filter box was first kept, then removed in the follow-up below); the back cover is generated (no back-cover image exists); the +91 and India selects are fixed; the
  detail breadcrumb ends with the book title; the payment backdrop is still the approximate SVG from section 19.
- **Bug found on the way:** BookDetail.jsx declared crossSell and upSell but never fetched them, so "Customers also bought"
  and "Upgrade your pick" could not appear. Both are now fetched from the existing endpoints.
- **Checked by running:** 
pm run build passes. A headless Edge run (puppeteer-core, outside the repo) took screenshots at
  1584x1073 that were compared by eye with the wireframes, and fixed the gaps it showed (payment card position and width, spacing
  above Reviews, confirmation width and button icon). A scripted flow passed 15 checks with no page errors: logged-out redirect,
  register, search, review with and without a star, add to cart, checkout with a new address, payment, confirmation, checkout with
  the saved address, and the orders, wishlist and writers pages. Test users, their orders and reviews were deleted afterwards and
  the stock and sold counts of the one book they bought were put back.
- **Not checked / known differences:** the illustrated background and book covers are not pixel-identical to the slides; the
  wireframe lists two cart items per row and always shows a Discount line, the live page does not; the admin screen was only
  loaded once after the stylesheet rewrite (no errors), not clicked through; there are still no UI tests in the repo.
- **Follow-up (owner's request):** the search/filter row was changed again to match the wireframe exactly: five boxes (Search,
  Language, Format, Price Range, Sort by) with muted grey values and chevrons, so the extra Publisher box was removed from the UI (the
  API and the ?brand= URL parameter still work). The category sidebar still scrolls but its scrollbar is hidden. Frontend only;
  checked with npm run build and a headless Edge run: five boxes in one row, the sidebar scrolls with no scrollbar gutter, and
  Format, Price Range, Sort and text search each change the results correctly, with no page errors.
  The owner then pointed out that the five boxes must always share one line: below 1300px wide an earlier responsive rule pushed Search
  onto its own row. That rule was removed; the row now stays on one line from about 1100px up (checked at 1584, 1440, 1366, 1280, 1100
  and 1000px, no horizontal scroll), with the boxes shrinking and the long Format label trimmed with an ellipsis only at about 1000px.
