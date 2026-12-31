# Security

What protects Book Worm, what each control costs, and what is not done. Related: [ARCHITECTURE](ARCHITECTURE.md),
[API-DOCUMENTATION](API-DOCUMENTATION.md), [TESTING](TESTING.md).

## 1. Authentication

- Passwords are hashed with BCrypt (`BCryptPasswordEncoder`); the hash is never returned by the API.
- Registration needs a password of 8 to 72 characters with at least one letter and one digit (72 is BCrypt's limit).
- A login failure answers 401 with one generic message, so it does not reveal whether the email exists.
- A successful login or registration returns a JWT signed with HMAC-SHA (`Keys.hmacShaKeyFor`), subject = email, lifetime
  120 minutes (`app.jwt.expiration-minutes`). `JwtAuthFilter` reads `Authorization: Bearer ...`, loads the user and sets
  the authority `ROLE_<role>` from the database on every request, so a role change takes effect without a new token.
- The API is stateless (no session, no cookie), so CSRF protection is switched off on purpose: nothing is sent
  automatically by the browser.
- Logout is client-side only: the token is discarded, there is no server-side revocation. A stolen token works until it
  expires.

## 2. Authorisation

| Rule | Where |
|---|---|
| `/api/auth/**`, Swagger and API docs, `/actuator/health`, `/error` are public | `SecurityConfig` |
| `GET` on books, categories, brands, authors and `/api/store` is public, except `/api/books/recommended` | `SecurityConfig` |
| `/api/admin/**` needs role `ADMIN`: 401 without a token, 403 for a customer | `SecurityConfig`, `AdminAndCatalogueIntegrationTest` |
| Everything else needs a valid token | `anyRequest().authenticated()` |
| Customers see only their own orders, addresses, wishlist, requests and shipments (404 for anyone else's) | Services look up by user |
| Guests do not see members-only categories or books only in them | `BookService` |

The first admin is created at startup from `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD`. There is no default admin and no
admin registration endpoint. A customer cannot make themselves admin: `role` is not part of any request body.

The admin UI separation (an admin sees only `/admin`) is a user-interface rule. The server still lets an admin call
customer endpoints; fixing that would be a separate rule in `SecurityConfig`.

## 3. Secrets

| Secret | Where it lives | Protection |
|---|---|---|
| `JWT_SECRET` (32+ characters) | Environment variable, or the git-ignored `backend/local.properties` | No default value: the app refuses to start without it. Tests use their own throwaway secret |
| Database password | `DB_PASSWORD`; the local default `postgres` is for development only | Change it for any shared environment |
| Admin password | `APP_ADMIN_PASSWORD` environment variable | Not stored in a file; the demo value must not be committed |
| GitHub token | The git-ignored `.env` at the repository root | `.gitignore` and `.bobignore` cover `.env*`, `local.properties`, `*.pem`, `*.key`, `*.jks`, `*.p12`, `*.pfx` |

Changing the JWT secret invalidates every issued token; users log in again.

## 4. Protecting the repository from the AI agent and from mistakes

- `.bob/rules/00-safety.md` forbids reading or printing secrets, pushing unasked, and editing applied migrations.
- `.bob/hooks/guard.mjs` (a `PreToolUse` hook) blocks: reading or writing `.env` and `local.properties`, editing an
  existing Flyway `V*.sql`, force pushes, credentials inside a git remote URL, and printing `.env` from the shell.
- `.bobignore` keeps secret files and build output away from Bob's file tools.
- The hook only guards Bob. It is not a substitute for a secret scanner in CI; there is none.

## 5. Input validation

| Input | Rule |
|---|---|
| Text fields | Maximum lengths on every request DTO (for example name 100, address line 200, review text 100, request title 200) |
| Email | Valid format, at most 254 characters |
| Address | State from the fixed list of 36, PIN `[1-9]\d{5}`, phone `(+91)?[6-9]\d{9}` |
| ISBN | Hyphens and spaces ignored; ISBN-10 or ISBN-13 checksum, else 400 |
| Search | At most 100 characters; `%` and `_` are matched literally; `sort` must be a known value; `minPrice` not above `maxPrice` |
| Cards | Luhn, CVV and expiry are checked; only a masked reference is stored, never the number or CVV |
| SQL | Spring Data and JPA parameter binding only; no string-built SQL |
| Output | Errors are RFC 7807 documents with generic text for unexpected errors; stack traces stay in the log. React escapes text, and the UI never uses `dangerouslySetInnerHTML` |

## 6. Integrity and concurrency

Money and stock controls are part of security: the order row is locked during payment so a customer is charged once,
`@Version` stops lost updates on books, orders, users and requests, and V5 adds database checks (`stock >= 0`, one
payment per order). Details are in [ARCHITECTURE](ARCHITECTURE.md) section 7.

## 7. Outbound calls

The only outbound call is to Open Library, to check an ISBN. The host comes from configuration (`app.book-lookup.base-url`,
default `https://openlibrary.org`), never from a request; the customer supplies only the ISBN, which has passed the
checksum (digits and `X`) before it is put in the URL path, so a request cannot be pointed at another server (no SSRF
from user input). The client follows redirects, because Open Library redirects ISBN URLs; the target is chosen by that
service, not by the customer. The call has a 3 second timeout and a failure never blocks the request.
`app.book-lookup.enabled=false` turns it off.

The browser (not the server) also loads book covers and author photos from `covers.openlibrary.org`. Those requests
carry no token and no user data, but Open Library can see the visitor's IP address and the images are not under our control.
The UI shows a fallback if one fails.

## 8. Known gaps

| Gap | Impact | Suggested fix |
|---|---|---|
| No rate limiting or lockout on login | Password guessing is possible | A filter or gateway limit per IP and per email |
| No token revocation, 120 minute lifetime | A stolen token works until it expires | Short-lived access token plus refresh token, or a deny list |
| Token kept in `localStorage` by the UI | Any script injected into the page could read it | An HttpOnly cookie, and a strict Content-Security-Policy |
| No HTTPS, security headers or CORS policy in the app | Needs a reverse proxy in production; the Vite proxy avoids CORS in development | Terminate TLS at a proxy and add headers there |
| The admin can call customer endpoints | Only the UI keeps the roles apart | Deny customer endpoints to `ADMIN` in `SecurityConfig` |
| Admin actions are not audit-logged | No record of who changed a price | Log admin writes with user and time |
| Coupons can be reused; unpaid orders never expire | Business abuse, not a data leak | Single-use flag and an expiry job |
| No dependency or secret scanning in CI | Known-vulnerable libraries could go unnoticed | Dependabot and a secret scanner |
| Demo database password `postgres` | Fine on a laptop, wrong anywhere else | Set `DB_PASSWORD` |
| Everything here was reviewed by reading and by the tests, not by a penetration test | Unknown issues may remain | An independent review |
