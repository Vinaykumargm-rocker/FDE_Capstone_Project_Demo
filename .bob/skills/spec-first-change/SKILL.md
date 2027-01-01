---
name: spec-first-change
description: Use when the user wants to add or change an API endpoint, request/response DTO, business rule or database column in Book Worm - guides the spec-first workflow (OpenAPI first, then Flyway migration, code, tests, UI, docs).
---

# Spec-first change (Book Worm)

The contract in `docs/openapi.yaml` is written and reviewed **before** any code. Follow these steps in order.

1. **Understand the request.** Read the relevant part of `docs/openapi.yaml`, `docs/ARCHITECTURE.md` and the services involved.
   If a decision is open (status codes, who may call it, entitlement for guests), ask with `ask_followup_question`.
2. **Edit the spec only.** Add or change paths and schemas in `docs/openapi.yaml`: every 2xx/4xx response, validation
   limits, auth (public / logged in / ADMIN) and the business rule in the description. `operationId` must equal the
   controller method name. Keep LF line endings.
3. **Validate.** `execute_command`: `python scripts/check-spec.py docs/openapi.yaml`. Fix unresolved refs and duplicates.
4. **Stop for review** if the change is more than trivial: summarise the new operations and the assumptions you made.
5. **Schema.** If columns/tables change, add `backend/src/main/resources/db/migration/V<next>__<name>.sql`. Never edit an existing
   V file (a hook blocks it). Update the entity; Hibernate only validates.
6. **Code.** DTO records in `dto/`, logic in `service/`, thin `controller/`, Spring Security rule in `SecurityConfig` if
   the path is new. Apply the guest/member entitlement check for any catalogue read.
7. **Tests.** Extend `ApiTestSupport`-based integration tests (401/403/404/409 paths too). A security or error-status
   change must also be checked against the running app, not only MockMvc.
8. **UI** (`frontend/src`) if the feature is customer-facing; `npm run build` must pass.
9. **Verify.** Use the `verify-bookworm` skill. Then export the running app's `/v3/api-docs.yaml` to
   `backend/target/openapi.generated.yaml` (git-ignored) and run
   `python scripts/check-spec.py docs/openapi.yaml backend/target/openapi.generated.yaml`.
10. **Docs.** Update `README.md`, `docs/ARCHITECTURE.md`, `docs/DATABASE-SCHEMA.md`, `docs/API-DOCUMENTATION.md` and `AI_USAGE.md` honestly: what Bob
    decided without asking, and what was not done.
