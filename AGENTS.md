# Book Worm - guide for IBM Bob (and other coding agents)

E-commerce book store: Spring Boot 3 / Java 21 REST API (`backend/`), PostgreSQL + Flyway, React + Vite UI (`frontend/`).
Read `README.md` for features and business rules, `docs/ARCHITECTURE.md` and `docs/DATABASE-SCHEMA.md` for the design and data model.

## Workflow: spec first
1. Change `docs/openapi.yaml` **first** (hand-maintained, source of truth). Never overwrite it with a re-export.
2. Validate it: `python scripts/check-spec.py docs/openapi.yaml` (unresolved `$ref`s, duplicate operation ids).
3. Then the schema (new Flyway file), then code, then tests, then the UI.
4. Last, export the running app's `/v3/api-docs.yaml` to `backend/target/openapi.generated.yaml` (git-ignored) and compare:
   `python scripts/check-spec.py docs/openapi.yaml backend/target/openapi.generated.yaml`.

## Commands
| Task | Command |
|---|---|
| Build + all tests (+ UI build) | `powershell -File scripts/verify.ps1` (or `./mvnw -B verify` in `backend/` and `npm run build` in `frontend/`) |
| Run backend + UI for a demo | `powershell -File scripts/run-local.ps1 -MockCarrier -Frontend` |
| Spec check | `python scripts/check-spec.py docs/openapi.yaml` |

## Code map (`backend/src/main/java/com/bookworm`)
`controller/` thin REST layer, `service/` business rules, `repository/` Spring Data, `entity/` JPA, `dto/` records,
`security/` JWT + `SecurityConfig`, `payment/` gateway interface + mock, `shipping/` mock carrier, `config/` seeder and
admin bootstrap, `exception/` RFC 7807 error handler, `lookup/` Open Library ISBN check, `validation/` Indian state and ISBN rules.

## Rules that must hold
- **Flyway:** `V1`-`V6` are applied and are never edited. A schema change is a new `V<n>__name.sql`. Hibernate only validates.
- **Roles:** `/api/admin/**` is ADMIN only; the UI shows an admin only the admin workspace (`/admin`). Guests (no token) must not see `membersOnly` categories or books that are
  only in them. New list/detail endpoints need the same entitlement check as `BookService`.
- **Money and stock:** orders are re-priced by `PricingService`; stock, gift points and refunds are changed exactly once
  (optimistic `@Version` plus the order row lock). Do not bypass these.
- **Tests:** MockMvc integration tests on H2 extend `ApiTestSupport`. Anything that passes through the servlet error
  dispatch (401/403) must also be checked against the running app, because MockMvc does not do error dispatch.
- **Style:** minimal change, follow the surrounding code, no unrelated refactors. Plain ASCII in source and docs.
- **Tone of docs:** `AI_USAGE.md` is honest about what Bob did and did not do. Update it when behaviour changes.

## Secrets and publishing (see `.bob/rules/00-safety.md`)
- Never read, print, log or commit secrets: `.env`, `local.properties`, tokens, `JWT_SECRET`, admin passwords.
- `JWT_SECRET` has no default (set the env var, or put `app.jwt.secret=...` in the git-ignored `backend/local.properties`).
- Never push, force-push or open a PR unless the user asks in that conversation. Publishing helper scripts are kept locally and are not in the repo.
- The ICA test-case generator (slide 11) is an external agent. Bob cannot run it; do not claim it was run.

## Bob configuration in this repo
`.bob/` holds the project setup: `settings.json` (hooks), `mcp.json`, `custom_modes.yaml`, `skills/`, `agents/`, `rules/`,
`hooks/`. `.bobignore` hides secrets and build output from Bob's file tools. See the "Working with IBM Bob" section in
`README.md`.
