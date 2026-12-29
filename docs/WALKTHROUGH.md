# 3-minute walkthrough script

Use this if you record the demo, or as the narrative behind `AI_USAGE.md`. Start the app first (see README).
Postman: import `docs/bookworm.postman_collection.json`; Swagger UI: `http://localhost:8080/swagger-ui.html`;
UI: `http://localhost:5173`.

| Time | Show | Say |
|---|---|---|
| 0:00 | The capstone PPT, then Bob's chat | "I gave Bob the wireframes and the nine-step workflow. It read the slides itself and flagged that Step 4 says MySQL while slide 11 mandates PostgreSQL. I decided: PostgreSQL for the app, H2 only for tests." |
| 0:25 | `docs/DESIGN.md` (ER diagram + traceability table) | "Bob derived 12 entities and mapped every wireframe element to an endpoint. Anything the slides do not specify, such as admin features, I left out on purpose." |
| 0:50 | Swagger UI | "The contract is exported from the running app. Catalogue is public; cart, orders and payments need a JWT." |
| 1:10 | UI: register, filter Self-help, sort by price, open a book, add to cart | "Prices, tax, delivery date and the Grand Total come from one `PricingService`, so cart preview and final order cannot disagree." |
| 1:40 | Cart: coupon `SAVE100`, new address, Pay Now. Pay with `4000 0000 0000 0002` | "Payment goes through a gateway interface. The mock gateway declines this card, the API returns 402 and the order stays pending, with no stock change." |
| 2:00 | Pay with `4111 1111 1111 1111` | "Success: stock reduced, gift points earned, cart cleared, all in one transaction." |
| 2:15 | Orders: Cancel | "Within 48 hours I can cancel; the gateway refund id is stored, stock and points are restored. After 48 hours the API returns 409." |
| 2:30 | Terminal: `mvn verify` (16 tests) and the CI workflow | "Tests run on every push in GitHub Actions; JaCoCo reports coverage." |
| 2:45 | `AI_USAGE.md` bugs section | "Bob caught real problems by running the app: a 401 on the OpenAPI YAML, a CSS grid overflow, and a stalled installer. Each was found by running it, not by reading code." |

Checklist before recording: PostgreSQL running, `mvn spring-boot:run`, `npm run dev`, browser zoom 100%.
