# Event Tickets API

[![CI](https://github.com/Paulzzrx/event-tickets-api/actions/workflows/ci.yml/badge.svg)](https://github.com/Paulzzrx/event-tickets-api/actions/workflows/ci.yml)

REST API to sell tickets for events. Admins create and manage events; users register, log in with a
JWT, buy tickets, list them and cancel them for a refund. Built with **Java 21 + Spring Boot 3**,
**Spring Security (stateless JWT)**, **PostgreSQL + Flyway** and tested with **JUnit 5, Mockito,
MockMvc and Testcontainers**.

## Features

- Register / login with **BCrypt** passwords and **JWT** tokens (HS256).
- Two roles: `USER` (buys tickets) and `ADMIN` (manages events, seeded by a migration).
- Events: create, update, cancel (canceling refunds every ticket automatically).
- Tickets: buy 1–5 per order, list my tickets, cancel up to 48h before the event.
- **No overselling**: `@Transactional` + optimistic lock (`@Version`) + a database `CHECK`.
- Database schema versioned with **Flyway** (same SQL runs on PostgreSQL and H2).
- Consistent error JSON for every error (validation, 401, 403, 404, 409, 422).
- Swagger UI with an **Authorize** button for the Bearer token.
- Docker Compose (PostgreSQL + app) and a multi-stage, non-root Dockerfile.
- GitHub Actions: unit tests job + Testcontainers PostgreSQL integration tests job.

## Security flow

```
1. POST /auth/register  {name, email, password}  -> password is stored as a BCrypt hash
2. POST /auth/login     {email, password}        -> BCrypt compares -> server signs a JWT
                                                    (subject = email, claim role, expires in 60 min)
3. Any protected call:  Authorization: Bearer <token>
       JwtAuthenticationFilter validates signature + expiration
       -> puts the user (email + ROLE_USER / ROLE_ADMIN) in the SecurityContext
       -> SecurityConfig rules decide: 401 (no/invalid token) or 403 (wrong role)
```

- The session is **stateless**: no server session, no cookies, so CSRF protection is disabled.
- The signing key comes from the `JWT_SECRET` environment variable (min. 32 characters).
  If it is missing (local dev), the app generates a random key on startup and logs a warning;
  tokens then stop working after a restart. No secret is committed to the repository.
- Demo admin (created by `V2__seed.sql`): `admin@example.com` / `Admin123!` — **demo only**,
  change it before any real deployment.

## Business rules

| Rule | Result |
|------|--------|
| Quantity per order must be 1 to 5 | `400` (validation) |
| Event does not exist | `404` |
| Not enough seats / sold out | `409 Conflict` |
| Two purchases change the same event at the same time | one wins, the other gets `409` (optimistic lock) |
| Event is canceled or already started | `422 Unprocessable Entity` |
| Cancel a ticket less than 48h before the event | `422` |
| Cancel a ticket that is already refunded | `422` |
| Cancel someone else's ticket | `404` (does not reveal that it exists) |
| Update capacity below tickets already sold | `422` |
| Admin cancels an event | event `CANCELED`, all active tickets `REFUNDED` |

### How overselling is prevented (simple version)

Buying runs in **one transaction** (`@Transactional`): read the event, check seats, increase
`ticketsSold`, save the ticket. Everything is committed together or rolled back together.

`Event` has a `@Version` column. When Hibernate saves the event it runs
`UPDATE events SET tickets_sold = ?, version = version + 1 WHERE id = ? AND version = ?`.
If two people read the event at the same moment, only the first update matches the version; the
second one updates 0 rows, Hibernate throws `ObjectOptimisticLockingFailureException` and the API
answers `409` ("please try again"). A `CHECK (tickets_sold <= capacity)` in the database is the
last line of defense. `ConcurrentPurchaseIT` proves it with 8 threads racing for the last seat on
a real PostgreSQL.

## Tech stack

Java 21 · Spring Boot 3.5 (Web, Data JPA, Validation, Security) · jjwt 0.13 · PostgreSQL 17 ·
H2 (dev) · Flyway · springdoc-openapi (Swagger UI) · JUnit 5 · Mockito · MockMvc ·
Testcontainers · Maven wrapper · Docker / Docker Compose · GitHub Actions

## How to run

### Option 1 — Docker Compose (PostgreSQL)

```bash
cp .env.example .env      # then edit POSTGRES_PASSWORD and JWT_SECRET
docker compose up --build
```

The API runs on http://localhost:8080. Flyway creates the tables and the seed data on startup.

### Option 2 — `dev` profile (no Docker, in-memory H2)

Requires JDK 21.

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

H2 runs in PostgreSQL compatibility mode and Flyway applies the **same** migrations, so the
schema is the same as production. Data is lost when the app stops.

To use your own PostgreSQL without Docker, set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and
`JWT_SECRET` and run without a profile.

### Environment variables

| Variable | Default | Description |
|----------|---------|-------------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/event_tickets` | JDBC URL |
| `DB_USERNAME` | `event_tickets` | DB user |
| `DB_PASSWORD` | *(empty)* | DB password |
| `JWT_SECRET` | *(empty → random key + warning)* | HMAC key, min. 32 chars |
| `JWT_EXPIRATION_MINUTES` | `60` | Token lifetime |
| `PORT` | `8080` | HTTP port |

## API docs

Swagger UI: http://localhost:8080/swagger-ui.html (OpenAPI JSON: `/v3/api-docs`).
Log in with `POST /auth/login`, click **Authorize** and paste the token.

## Endpoints

| Method | Path | Access | Description |
|--------|------|--------|-------------|
| POST | `/auth/register` | Public | Create a USER account |
| POST | `/auth/login` | Public | Get a JWT |
| GET | `/events` | Public | List events |
| GET | `/events/{id}` | Public | Get one event |
| POST | `/events` | ADMIN | Create an event |
| PUT | `/events/{id}` | ADMIN | Update an event |
| POST | `/events/{id}/cancel` | ADMIN | Cancel an event and refund its tickets |
| POST | `/events/{id}/tickets` | USER | Buy 1–5 tickets |
| GET | `/tickets/me` | USER | List my tickets |
| POST | `/tickets/{id}/cancel` | USER | Cancel my ticket (refund), up to 48h before |

Error format (same for every error):

```json
{
  "timestamp": "2026-12-21T01:18:33.487Z",
  "status": 409,
  "error": "Conflict",
  "message": "Event is sold out",
  "path": "/events/3/tickets"
}
```

Validation errors also include `"fieldErrors": [{"field": "quantity", "message": "..."}]`.

## Example: register → login → buy

```bash
BASE=http://localhost:8080

# 1. Register a user
curl -X POST $BASE/auth/register -H "Content-Type: application/json" \
  -d '{"name":"Ana","email":"ana@example.com","password":"password123"}'

# 2. Login and keep the token
TOKEN=$(curl -s -X POST $BASE/auth/login -H "Content-Type: application/json" \
  -d '{"email":"ana@example.com","password":"password123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')

# 3. See the events and buy 2 tickets for event 1
curl $BASE/events
curl -X POST $BASE/events/1/tickets -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"quantity":2}'

# 4. My tickets
curl $BASE/tickets/me -H "Authorization: Bearer $TOKEN"

# Without a token -> 401
curl -i $BASE/tickets/me
```

Admin actions use the same steps with the seeded admin account.

## Project structure

```
src/main/java/io/github/paulzzrx/eventtickets
├── config/        ClockConfig (testable "now"), OpenApiConfig (Swagger + Bearer button)
├── controller/    AuthController, EventController, TicketController
├── dto/           Request/response records with Bean Validation
├── entity/        User, Event (@Version), Ticket + enums
├── exception/     ApiError, GlobalExceptionHandler, NotFound/Conflict/BusinessRule exceptions
├── repository/    Spring Data JPA repositories
├── security/      SecurityConfig, JwtService, JwtAuthenticationFilter
└── service/       AuthService, EventService, TicketService (business rules)
src/main/resources
├── application.yml / application-dev.yml
└── db/migration/  V1__create_tables.sql, V2__seed.sql
src/test/java/...
├── service/       Mockito unit tests (TicketService, EventService)
├── security/      JwtService unit tests
├── controller/    MockMvc tests: auth, 401/403, purchase flow (H2)
└── integration/   Testcontainers PostgreSQL tests (*IT, tag "integration")
```

## Tests

```bash
./mvnw verify                 # unit + MockMvc tests (H2). No Docker needed.
./mvnw verify -Pintegration   # also runs the Testcontainers tests (needs Docker)
```

- **Unit tests (Mockito)**: ticket purchase and cancellation rules, event update/cancel, JWT.
- **MockMvc tests** (full Spring context on H2): register/login, validation errors,
  401 without/invalid token, 403 with the wrong role, buy until sold out → 409.
- **Integration tests** (tagged `integration`, classes `*IT`): real PostgreSQL in Docker —
  Flyway migrations, full HTTP purchase flow and a concurrent "last seat" race.
  They are excluded from the default build and run in the CI `integration-tests` job.

## What I learned

- How Spring Security's filter chain works and how to plug a JWT filter into it.
- The difference between 401 (who are you?) and 403 (you can't do this).
- Storing passwords with BCrypt and never returning them in responses.
- Versioning a database with Flyway and writing SQL that works on PostgreSQL and H2.
- Using `@Transactional` to keep related changes atomic.
- Preventing race conditions with optimistic locking (`@Version`) and testing it with real threads.
- Using Testcontainers to test against the real database, and Maven profiles/JUnit tags to
  separate fast tests from Docker tests.

## Next steps

- Automatic retry when the optimistic lock fails (e.g. Spring Retry).
- Refresh tokens and logout (token blacklist).
- Pagination and filters on `GET /events` (date, venue, available only).
- Ticket QR codes and check-in at the door.
- Payment status (`PENDING` → `PAID`) with a fake payment provider.
- Rate limiting on `/auth/login`.

## License

[MIT](LICENSE) © 2026 Paulo Santos
