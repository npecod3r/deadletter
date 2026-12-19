# DeadLetter

**Reliable webhook delivery with a visible failure history.** DeadLetter accepts a message once, retries transient failures with exponential backoff, and keeps a durable record when delivery exhausts its retry budget.

## First milestone

- Register a delivery using a destination URL and idempotency key.
- Claim due rows with `FOR UPDATE SKIP LOCKED` and a short worker lease, then POST their JSON payload to the destination.
- Retry up to five times with exponential delays and jitter.
- Inspect each attempt and manually replay a dead delivery.
- Persist messages and attempt history in PostgreSQL; reject duplicate destination/key pairs.

## Run locally

Requires Docker. From this directory run `docker compose -f compose.yaml up --build`; the API is at `http://localhost:8080` and health is at `/actuator/health`.

Submit a delivery:

```sh
curl -i http://localhost:8080/api/deliveries \
  -H 'Content-Type: application/json' \
  -d '{"destination":"https://example.com/hooks/orders","idempotencyKey":"order-42-paid","payload":"{\"orderId\":42,\"event\":\"paid\"}"}'
```

List deliveries with `GET /api/deliveries`, inspect `GET /api/deliveries/{id}/attempts`, and replay with `POST /api/deliveries/{id}/replay`.

## Architecture

```mermaid
flowchart LR
    Client --> API[Spring REST API]
    API --> DB[(PostgreSQL)]
    Worker[Scheduled delivery worker] --> DB
    Worker --> Target[Webhook receiver]
    Worker --> History[Append-only attempt history]
```

The first slice uses a PostgreSQL-backed worker so the reliability mechanics are easy to run locally. Row claims use PostgreSQL locking, leases, and skip-locked selection to prevent routine duplicate work across worker instances. Delivery is at-least-once: a process can lose its lease after sending and before persisting success, so receivers should honor the forwarded idempotency key. HMAC signatures, destination allowlists/SSRF protection, payload encryption, and a real HTTP receiver delivery test are planned before calling this production-ready.

## Status values

`PENDING` waits for its next retry time, `DELIVERED` records success, and `DEAD` means the retry budget was exhausted. Manual replay resets the delivery budget while preserving its historical attempts.

## Stack

Java 21 · Spring Boot 3.5 · Spring Data JPA · PostgreSQL 17 · Flyway · Docker Compose · Testcontainers · GitHub Actions
