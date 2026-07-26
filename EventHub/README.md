# EventHub — Campus Event Registration API

A backend REST API for a training center to publish events, manage
participants, and handle capacity-limited registrations — replacing chat
announcements and spreadsheet tracking. Built with Spring Boot, secured with
database-backed accounts and JWT bearer tokens, and role-authorized between
`EVENT_ADMIN` and `PARTICIPANT`.

## Versions

- Java **17** (project targets `<java.version>17` in `pom.xml`; build/test performed on a JDK 21 toolchain, which is source/target-compatible with 17)
- Spring Boot **3.3.4**
- Database: **H2** — file mode (`jdbc:h2:file:./data/eventhub`) for normal runtime, in-memory for `@DataJpaTest`/`@SpringBootTest`
- JWT library: **JJWT 0.12.x** (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`)
- Lombok (`@Getter`/`@Setter`/`@NoArgsConstructor` on entities only, to avoid hand-written boilerplate accessors — no business logic is generated)

## Architecture / object graph

```
HTTP request
  → *Controller (@RestController, constructor-injected *Service interface + PageRequestFactory)
      → *Service interface  (no HTTP/ResponseEntity concerns)
          → *ServiceImpl (@Service, @Transactional, constructor-injected Repository + Mapper + Clock)
              → Spring Data JPA Repository (JpaRepository<Entity, Long>)
                  → Entity (JPA, package-private constructor + static factory methods)
      ← *Mapper (@Component) converts Entity → response DTO
  ← GlobalExceptionHandler (@RestControllerAdvice) converts thrown exceptions to ErrorResponse
```

Package responsibilities:

- `config` — infrastructure beans: `ClockConfig` (UTC `Clock`, injected everywhere instead of `Instant.now()`), `JwtProperties`/`PaginationProperties`/`AdminBootstrapProperties` (`@ConfigurationProperties`, auto-registered via `@ConfigurationPropertiesScan` on the main class), `PasswordEncoderConfig`, `AdminBootstrapRunner` (`ApplicationRunner`).
- `domain` / `domain.stat` — the three required JPA entities plus enums (`EventStatus`, `RegistrationStatus`, `Role`).
- `repository` — `JpaRepository` interfaces only; no in-memory storage.
- `dto` — request/response records, one per use case (`event`, `participant`, `registration`, `auth`, `common`).
- `exception` — domain exception hierarchy (`ApiException` base) + `GlobalExceptionHandler`.
- `mapper` — `Entity → DTO` conversion, kept out of controllers and services.
- `service` / `service.impl` — interfaces the controllers depend on, plus their `@Service` implementations. This is the requested interface/impl separation: controllers, and everything else in the app, only ever reference the interface type.
- `security` / `security.impl` — `UserPrincipal`, `CustomUserDetailsService`, `JwtService` (interface) + `JwtServiceImpl`, `JwtAuthenticationFilter`, `SecurityConfig`, entry point/access-denied handler.
- `controller` / `controller.support` — `@RestController`s and the shared `PageRequestFactory` pagination helper.

Spring wires this by component-scanning `com.eventhub` from `EventHubApplication` (`@SpringBootApplication`); every collaborator above is constructor-injected — no field injection, no `@Autowired` on fields.

## Prerequisites

- JDK 21
- Maven (or use the included `./mvnw` wrapper)
- Docker (for the container packaging task)
- An HTTP client: `curl`, Postman, or an IDE HTTP client (`requests.http` is included)

## Build, test, run

```bash
# Build + unit/slice/integration tests
./mvnw clean verify

# Run only the tests
./mvnw test

# Run the executable JAR
./mvnw clean package -DskipTests
java -jar target/eventhub.jar

# Or run directly without packaging
./mvnw spring-boot:run
```

### Container

```bash
docker build -t eventhub .
docker run -p 8080:8080 \
  -e JWT_SECRET="a-long-random-production-secret-at-least-32-bytes" \
  -e ADMIN_PASSWORD="a-strong-password" \
  eventhub
```

The image runs as a dedicated non-root `eventhub` user (created in the
Dockerfile with `useradd --system`), and no credential or environment-specific
value is baked into the image — everything sensitive is read from environment
variables at container start.

## Configuration (environment variables)

| Variable | Default | Purpose |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP port |
| `DB_URL` | `jdbc:h2:file:./data/eventhub;AUTO_SERVER=TRUE` | JDBC URL — point at PostgreSQL/MySQL/etc. for production |
| `DB_USERNAME` / `DB_PASSWORD` / `DB_DRIVER` | `sa` / _(empty)_ / `org.h2.Driver` | Datasource credentials/driver |
| `JPA_DDL_AUTO` | `update` | Hibernate schema strategy |
| `JWT_SECRET` | dev-only placeholder | HMAC-SHA signing key. **Must** be overridden (≥32 bytes) for any non-local environment |
| `JWT_EXPIRATION_MINUTES` | `60` | Access token lifetime |
| `JWT_ISSUER` | `eventhub-api` | Token `iss` claim; also validated on every parse |
| `ADMIN_BOOTSTRAP_ENABLED` | `true` | Seed one `EVENT_ADMIN` account at startup if it doesn't already exist |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` / `ADMIN_FULL_NAME` | placeholders | Credentials for the seeded admin — override `ADMIN_PASSWORD` outside local dev |
| `H2_CONSOLE_ENABLED` | `false` | Enable the H2 web console (dev only) |

`eventhub.pagination.default-page-size` (20) and `max-page-size` (100) are set
in `application.yml` directly rather than via environment variables, since
they're part of the API contract, not deployment configuration.

`src/test/resources/application-test.yml` (profile `test`) overrides the
datasource to an in-memory H2 instance, uses a separate test-only JWT secret,
and disables admin bootstrap so tests control account creation explicitly.

## Endpoint summary

| Method | Path | Auth | Success | Notes |
|---|---|---|---|---|
| POST | `/api/auth/register` | public | `201` | Always creates `PARTICIPANT` + linked `Participant`; no role field accepted |
| POST | `/api/auth/login` | public | `200` | Returns `{ accessToken, tokenType, expiresInSeconds }` |
| POST | `/api/events` | `EVENT_ADMIN` | `201` + `Location` | New event starts `DRAFT` |
| GET | `/api/events/{id}` | public | `200` | |
| GET | `/api/events` | public | `200` | Filters: `keyword`, `status`, `startFrom`; paginated |
| PUT | `/api/events/{id}` | `EVENT_ADMIN` | `200` | Full replace incl. `status`; `availableSeats` is server-derived, never client-set |
| POST | `/api/events/{id}/cancellations` | `EVENT_ADMIN` | `200` | Returns updated event (see design notes) |
| POST | `/api/participants` | `EVENT_ADMIN` | `201` + `Location` | |
| GET | `/api/participants/{id}` | `EVENT_ADMIN` | `200` | |
| GET | `/api/participants` | `EVENT_ADMIN` | `200` | Paginated |
| POST | `/api/events/{id}/registrations` | `PARTICIPANT` (self) / `EVENT_ADMIN` (any) | `201` + `Location` | Body `{ "participantId": <optional for PARTICIPANT> }` |
| GET | `/api/events/{id}/registrations` | `EVENT_ADMIN` | `200` | Paginated |
| DELETE | `/api/events/{id}/registrations/{regId}` | `PARTICIPANT` (own) / `EVENT_ADMIN` | `204` | No body |
| GET | `/actuator/health` | public | `200` | |
| GET | `/actuator/info`, `/actuator/metrics/**` | `EVENT_ADMIN` | `200` | |

Every route not listed above is denied by default
(`anyRequest().denyAll()` in `SecurityConfig`), so a future endpoint is
unreachable until deliberately added to the matrix.

Example requests/responses for every group above are in
[`requests.http`](./requests.http) (IntelliJ HTTP Client format — adapt the
`###` blocks to `curl` if preferred). Sample workflow:

```bash
curl -s -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"fullName":"Nguyen Thanh","email":"thanh@example.com","password":"SecurePass123"}'

curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"thanh@example.com","password":"SecurePass123"}'
# => {"accessToken":"eyJ...","tokenType":"Bearer","expiresInSeconds":3600}
```

## Pagination

`page`, `size` query parameters on every list endpoint. `size` is clamped to
`eventhub.pagination.max-page-size` (default 100); an unspecified or
non-positive `size` falls back to `default-page-size` (20). Every result is
sorted deterministically: the endpoint's natural sort field
(`startAt` for events, `fullName` for participants, `registeredAt desc` for
registrations) plus a mandatory `id` tie-breaker, so paging is stable even
when sort-key values repeat. Response envelope:

```json
{
  "content": [ /* ... */ ],
  "page": 0,
  "size": 20,
  "totalElements": 42,
  "totalPages": 3,
  "last": false
}
```

## Error contract

Every `4xx`/`5xx` response — including Spring Security failures — uses the
same shape:

```json
{
  "timestamp": "2026-07-19T10:00:00Z",
  "status": 404,
  "code": "RESOURCE_NOT_FOUND",
  "message": "event 99 was not found",
  "path": "/api/events/99",
  "violations": []
}
```

`code` is a stable enum (`ErrorCode`) a client can branch on;
`violations` is populated only for `VALIDATION_FAILED` (400) responses, one
entry per invalid field. No response ever contains a stack trace, SQL text,
an implementation class name, or a secret — unexpected exceptions are logged
server-side (`GlobalExceptionHandler.handleUnexpected`) and answered with a
generic `500`.

| Status | When |
|---|---|
| 400 `VALIDATION_FAILED` / `MALFORMED_REQUEST` | Bean Validation failure, unreadable JSON, wrong param type |
| 401 `AUTHENTICATION_FAILED` | Missing/invalid/expired/tampered token, or bad login credentials, or disabled account |
| 403 `ACCESS_DENIED` | Authenticated but wrong role, or acting on behalf of another participant |
| 404 `RESOURCE_NOT_FOUND` | Event/participant/registration not found |
| 409 `DUPLICATE_EMAIL` / `DUPLICATE_REGISTRATION` / `INVALID_EVENT_STATE` / `EVENT_FULL` / `INVALID_CANCELLATION` | State/uniqueness conflicts |
| 500 `INTERNAL_ERROR` | Unexpected server failure |

## Business rules & transactions

- **Registration** (`RegistrationServiceImpl.register`, `@Transactional`):
  validates event+participant exist, event is `OPEN`, `startAt` is still in
  the future, and `availableSeats > 0`; checks for an existing row for the
  (event, participant) pair; then either reactivates a cancelled row or
  inserts a new `ACTIVE` one, and decrements `availableSeats` — all inside one
  transaction. Any rule failure throws before any write, so the registration
  and seat count are left untouched (see `RegistrationServiceTest` for proof).
- **Registration integrity strategy**: `registrations` has a unique
  constraint on `(event_id, participant_id)` — at most one row, active or
  cancelled, ever exists per pair. Re-registering after cancellation reuses
  that row (`Registration.reactivate`) rather than inserting a second one.
  This is what keeps "no more than one active registration per pair" true
  even under a plain check-then-act sequence, backed by a database
  constraint and proven in `RegistrationRepositoryTest` (flush + expect
  `DataIntegrityViolationException` on a genuine duplicate insert).
- **Cancellation** (`RegistrationServiceImpl.cancel`): loads the registration
  scoped to the event in the path, requires `ACTIVE` status, sets `CANCELLED`
  + `cancelledAt`, and restores exactly one seat. Repeating a cancellation on
  an already-cancelled registration returns `409 INVALID_CANCELLATION` (not a
  silent no-op) specifically so it can never restore more than one seat.
- **Event cancellation** blocks new registrations (`register()` requires
  `status == OPEN`) but does **not** bulk-cancel existing active
  registrations — that is documented here as optional scope, not
  implemented.
- **Capacity change on update**: `availableSeats` is never accepted from the
  client on create or update. On `PUT`, the service re-derives it as
  `newCapacity - (oldCapacity - oldAvailableSeats)`; if that would go
  negative (capacity dropped below active registrations already taken), the
  update is rejected with `409 INVALID_EVENT_STATE`.
- **Transactions**: write use cases are `@Transactional`; read use cases are
  `@Transactional(readOnly = true)`. Entities are loaded and mutated through
  their managed JPA instances inside the transaction (e.g.
  `event.decrementAvailableSeats()`), relying on dirty-checking rather than
  calling `save()` on every mutation — `save()` is only called explicitly for
  new entities or where a race is defended against (see below).
- **Concurrency limitation (documented, not fixed)**: `availableSeats` is a
  denormalized counter read-then-decremented inside a single transaction.
  Under concurrent requests racing for the last seat, two transactions can
  both observe `availableSeats > 0` before either commits — a classic
  lost-update that can oversell by a small margin under high concurrency.
  Closing this fully would require pessimistic locking
  (`SELECT ... FOR UPDATE`) or optimistic locking with retry using the
  `@Version` field already present on `Event`. Per the assignment scope, this
  is flagged as optional hardening and intentionally not implemented.

## Validation

Bean Validation (`@Valid`) on every request body:

- `title`/`description`/`location`: `@NotBlank` + `@Size(max=...)`.
- `capacity`: `@NotNull @Positive`.
- Create-time `startAt`: `@NotNull @Future`.
- `availableSeats` is not a field on any request DTO — a client cannot set it.
- Participant `fullName`: `@NotBlank`; `email`: `@NotBlank @Email`.
- Pagination `page`/`size` are bounded server-side in `PageRequestFactory`,
  not by validation annotations, since out-of-range values are clamped
  rather than rejected.

## Security: accounts, login, JWT, authorization

**Account model.** `UserAccount { id, email (unique), passwordHash, role, enabled, createdAt, participant }`.
Roles are `EVENT_ADMIN` and `PARTICIPANT`. A `PARTICIPANT` account is always
linked 1:1 to a `Participant` record, created in the same transaction as the
account (`AuthServiceImpl.register`). `EVENT_ADMIN` accounts have no
`Participant` record.

**Password policy.** Passwords are hashed with Spring Security's
`DelegatingPasswordEncoder` (BCrypt by default) — a one-way, adaptive hash.
Raw passwords are never stored, logged, or compared as strings; login goes
through `AuthenticationManager` → `DaoAuthenticationProvider` →
`CustomUserDetailsService` (implements `UserDetailsService`) + the
`PasswordEncoder` bean.

**Registration endpoint.** `POST /api/auth/register` has no `role` field in
its request DTO at all — there is nothing for a client to escalate with. The
service always assigns `PARTICIPANT`.

**Admin bootstrap.** `AdminBootstrapRunner` (an `ApplicationRunner`) creates
exactly one `EVENT_ADMIN` account at startup, idempotently (skipped if the
configured email already exists), from `ADMIN_EMAIL`/`ADMIN_PASSWORD`
environment variables. No real password is committed — the in-repo default
is a documented placeholder for local development only, and the runner can
be disabled entirely with `ADMIN_BOOTSTRAP_ENABLED=false`.

**Login flow.** `POST /api/auth/login` → `AuthenticationManager.authenticate(...)`
→ on success, `JwtServiceImpl` issues an HS256-signed token containing:
`sub` (account id), `email`, `role`, `participantId` (participants only),
`iss`, `iat`, `exp`. On any authentication failure (bad password, disabled
account) a `401 AUTHENTICATION_FAILED` is returned with a generic
"Invalid email or password" message — never revealing which part was wrong.

**Token verification.** `JwtAuthenticationFilter` (`OncePerRequestFilter`,
registered before `UsernamePasswordAuthenticationFilter`) reads
`Authorization: Bearer <token>`, verifies signature + expiration + issuer +
structure via `JwtServiceImpl.parseAndValidate`, then re-loads the account
from the database by the token's subject and checks `enabled` — so a token
cannot outlive an account being disabled after it was issued. On any failure
(missing header, tampered/expired/malformed token, unknown or disabled
account) the security context is simply left unauthenticated; downstream,
`RestAuthenticationEntryPoint` turns that into `401`. Session management is
`STATELESS` — no HTTP session is ever created or consulted.

**Authorization.** `SecurityConfig` builds one component-based
`SecurityFilterChain` implementing the exact matrix from the assignment
(see the endpoint table above), ending in `anyRequest().denyAll()`.
`RestAccessDeniedHandler` returns the same `ErrorResponse` shape as
`GlobalExceptionHandler` for `403`s raised inside the filter chain;
`GlobalExceptionHandler` handles the equivalent cases raised inside a
controller/service call (e.g. `AccessDeniedException` thrown by
`RegistrationServiceImpl` when a participant targets someone else's
identity).

**Ownership.** A `PARTICIPANT`'s `participantId` is resolved from their JWT
(`UserPrincipal.getParticipantId()`), never taken at face value from a
request body. `RegistrationServiceImpl` is the single place that enforces
"a participant may not act on behalf of another participant" — the
controller only decides whether the caller is acting as themselves (their
own id) or, if `EVENT_ADMIN`, on behalf of an explicitly named participant.

**CSRF / CORS.** CSRF is disabled: this is a stateless bearer-token API with
no browser session/cookie for CSRF to target, and every mutating request
already requires an `Authorization: Bearer` header a third-party site cannot
obtain. CORS is not configured at all — no browser client origin is part of
this assignment's required scope, so no mapping is registered rather than
risking an overly permissive default (never combine wildcard origins with
credentials).

**401 vs 403 example.**

```bash
# No token at all -> 401
curl -i -X POST http://localhost:8080/api/events -H 'Content-Type: application/json' -d '{}'
# HTTP/1.1 401
# {"code":"AUTHENTICATION_FAILED", ...}

# Valid PARTICIPANT token calling an EVENT_ADMIN-only endpoint -> 403
curl -i -X POST http://localhost:8080/api/events \
  -H "Authorization: Bearer $PARTICIPANT_TOKEN" -H 'Content-Type: application/json' -d '{}'
# HTTP/1.1 403
# {"code":"ACCESS_DENIED", ...}
```

**Disabled account contract.** A disabled `UserAccount` cannot log in
(`DaoAuthenticationProvider`'s pre-auth check throws `DisabledException`,
mapped by `GlobalExceptionHandler` to `401 AUTHENTICATION_FAILED`), and an
already-issued token for an account disabled afterward stops working on the
next request, because `JwtAuthenticationFilter` re-checks `enabled` against
the database on every call rather than trusting the token alone.

## Test-scope summary

| Scope | File(s) | What it proves |
|---|---|---|
| Service unit (JUnit + Mockito, no Spring context) | `RegistrationServiceTest` | Every registration/cancellation rule in isolation: success, full capacity, duplicate, wrong status, started event, missing event/participant, ownership denial, and that failed rules never mutate seats or save anything. Uses a fixed `Clock` for deterministic "must be in the future" checks. |
| Web slice (`@WebMvcTest`, `MockMvc`, service mocked) | `EventControllerWebTest`, `ParticipantControllerWebTest`, `AuthControllerWebTest` | `201` + `Location` on create, query-param binding + JSON shape on search/list, `400` + field violations on invalid input (and that the service is never called), `404`/`409` exception mapping, `401` on bad login credentials with no token in the body. `RegistrationController`'s ownership rules are exercised with a real security context in `SecurityIntegrationTest` instead, since they depend on `@AuthenticationPrincipal`. |
| Persistence (`@DataJpaTest`, real H2, flushed) | `EventRepositoryTest`, `ParticipantRepositoryTest`, `RegistrationRepositoryTest` | Custom paginated search query, participant email uniqueness constraint (flush → `DataIntegrityViolationException`), and the registration `(event_id, participant_id)` integrity strategy under a real constraint violation. |
| Full application (`@SpringBootTest` + `MockMvc`, profile `test`) | `SecurityIntegrationTest` | All 11 required security scenarios (see Task 5 checklist below) plus one complete HTTP-to-database workflow: register → login → admin opens an event → participant registers (seat count decrements in the DB, verified via a follow-up `GET`) → participant cancels (seat count restored, verified again). Every test method is `@Transactional` (auto-rollback) and uses per-test unique emails, so tests do not depend on execution order. |

Run everything: `./mvnw test`.

## Actuator

Exposed over HTTP: `health` (public), `info` and `metrics` (`EVENT_ADMIN`
only, per the required authorization matrix).

```bash
curl http://localhost:8080/actuator/health
# {"status":"UP"}   -- liveness/basic health signal; no auth required so
#                       orchestrators and uptime checks can call it freely

curl -H "Authorization: Bearer $ADMIN_TOKEN" http://localhost:8080/actuator/info
# {"app":{"name":"EventHub","description":"Campus Event Registration API","version":"1.0.0"}}
#   -- build/app metadata only, no secrets

curl -H "Authorization: Bearer $ADMIN_TOKEN" http://localhost:8080/actuator/metrics/jvm.memory.used
#   -- one metric's current value, useful for basic operational visibility
```

No liveness/readiness probes are configured beyond the single `health`
endpoint — this assignment does not require Kubernetes-style probe
separation, so `management.endpoint.health.probes` is left at its default
(disabled). If enabled in a future iteration, `/actuator/health/liveness`
would answer "is the process alive" (a `DOWN` here means "restart the
container") while `/actuator/health/readiness` would answer "can it currently
serve traffic" (a `DOWN` here means "stop routing to it, but don't
necessarily restart it") — those have different operational consequences and
should not be conflated.

## AI-assistance disclosure

This project's scaffolding (entity/enum/repository/config layer) was already
in place before AI assistance began. AI assistance (Claude) was used to
implement everything built on top of that foundation: DTOs, the exception
hierarchy and `GlobalExceptionHandler`, mappers, the service
interface/implementation split, the full JWT + Spring Security stack
(`JwtService`/`JwtServiceImpl`, `JwtAuthenticationFilter`, `SecurityConfig`,
`CustomUserDetailsService`, entry point/access-denied handler), all
controllers, the test suite (unit/web/JPA/full-application), the
`Dockerfile`, and this `README.md`. All generated code was reviewed line by
line against the assignment's required behavior before inclusion; every
class is understood and explainable, not just pasted in.

## Requirement checklist

- [x] Task 1 — Spring Boot foundation, layered packages, constructor injection, `Clock` bean, `application.yml`, `test` profile, three entities with `jakarta.*`.
- [x] Task 2 — REST controllers, path/query params, paginated filtered search, bounded page size + deterministic tie-breaker sort, separate DTOs per use case, correct status codes/`Location`, `requests.http` examples.
- [x] Task 3 — JPA repositories with the required derived/custom queries, all registration/cancellation rules, transaction boundaries, unique constraints, documented concurrency limitation.
- [x] Task 4 — Bean Validation on every request DTO, full domain exception hierarchy, centralized `@RestControllerAdvice`, one documented `ErrorResponse` contract, correct 400/404/409/500 mapping, no leaked internals.
- [x] Task 5 — `UserAccount` entity, database-backed login via `AuthenticationManager`/`UserDetailsService`/`PasswordEncoder`, BCrypt hashing, JWT issuance/verification, stateless `JwtAuthenticationFilter`, component-based `SecurityFilterChain` with deny-by-default, ownership enforcement, all 11 required security tests.
- [x] Task 6 — Unit (Mockito), web-slice (`@WebMvcTest`), persistence (`@DataJpaTest`), and full-application (`@SpringBootTest`) tests, each asserting real outcomes/DB state, isolated via `@Transactional`.
- [x] Task 7 — Spring Boot Maven plugin executable JAR, multi-stage `Dockerfile` running as non-root, env-var configuration for port/DB, Actuator with only `health`/`info`/`metrics` exposed, this README.
