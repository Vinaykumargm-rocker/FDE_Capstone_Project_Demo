---
name: run-bookworm-demo
description: Use when the user wants to start Book Worm locally for a demo or manual testing - PostgreSQL, backend, UI, optional mock carrier and admin account.
---

# Run Book Worm locally

1. **PostgreSQL** must be running with database `bookworm` (default user/password `postgres`/`postgres`, port 5432; see
   README). If it is not running, tell the user how to start their installation; do not install anything.
2. **JWT secret:** `JWT_SECRET` env var or a git-ignored `backend/local.properties` with `app.jwt.secret=...`. Do not read or print
   it; if neither exists, tell the user to create one.
3. **Start** (long-running, so use `background: true`):
   `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/run-local.ps1 -MockCarrier -Frontend`
   - `-MockCarrier` makes shipments advance every 3 seconds so returns can be demonstrated.
   - `-AdminEmail owner@example.com` creates/promotes an admin; the password comes from `APP_ADMIN_PASSWORD` or a prompt.
4. **Check:** `GET http://localhost:8080/api/books/bestsellers` returns books; the UI is at `http://localhost:5173`,
   Swagger UI at `http://localhost:8080/swagger-ui.html`.
5. If port 8080 is busy, a previous backend is still running: stop that `java` process first.
6. Demo path: register, add to cart, address, order, pay with `4111 1111 1111 1111`, watch the shipment reach DELIVERED,
   request a return on `/orders`.
