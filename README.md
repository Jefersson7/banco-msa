# banco-msa

Two independent Spring Boot services for customer and account management. Each service owns its
PostgreSQL database, with no shared tables or foreign keys. Customer validation is synchronous when
fresh data is required, while account opening and deactivation are handled asynchronously through
domain events.

| Service | Port | Database | Responsibility |
|---|---|---|---|
| `msa-clientes` | 8081 | `clientes_db` | Customers, personal data, status and lifecycle |
| `msa-cuentas` | 8082 | `cuentas_db` | Accounts, movements and account statements |

## Architecture

```mermaid
flowchart LR
  U["Client / Postman"] -->|REST| C["msa-clientes :8081"]
  U -->|REST| A["msa-cuentas :8082"]
  C -->|"AFTER_COMMIT event + @Async"| A
  A -->|"GET /clientes/{id}"| C
  C --> DB1[("clientes_db")]
  A --> DB2[("cuentas_db")]
```

- `msa-clientes` owns customer data and lifecycle. Creating or deactivating a customer publishes a
  domain event.
- `msa-cuentas` owns accounts and movements. Before opening an account it asks `msa-clientes`
  whether the customer exists and is active.
- **Synchronous path:** `msa-cuentas` calls `GET /clientes/{clientId}` when it needs the current
  customer status, for example before opening an account or building a statement.
- **Asynchronous path:** `msa-clientes` publishes `ClientRegisteredEvent` and
  `ClientDeactivatedEvent`. Listeners run after the transaction commits and call `msa-cuentas` to
  open the account or deactivate its active accounts.
- There are no shared tables and no cross-service foreign keys. Each database is private to its
  service.

## Stack

- Java 21
- Spring Boot 4.1.1 (Spring MVC, Spring Data JPA, Bean Validation, Actuator)
- PostgreSQL 16
- Docker Compose
- Maven Wrapper
- JUnit 6, Mockito and AssertJ
- Testcontainers (PostgreSQL) for integration tests

## Configuration

Configuration is resolved in this order: **environment variables → `.env` file → defaults in
`application.yml`**. In development the source of truth is the `.env` file at the repository root,
shared by Docker Compose and both services.

| Variable | Purpose |
|---|---|
| `DB_USER` / `DB_PASSWORD` | Credentials for both databases |
| `DB_CLIENTES_HOST` / `_PORT` / `_NAME` | Where `msa-clientes` finds its database |
| `DB_CUENTAS_HOST` / `_PORT` / `_NAME` | Where `msa-cuentas` finds its database |
| `CUENTAS_BASE_URL` | URL of `msa-cuentas` as seen from `msa-clientes` |
| `CLIENTES_BASE_URL` | URL of `msa-clientes` as seen from `msa-cuentas` |

Both services import the root `.env` with `spring.config.import`, so changing a credential in
`.env` affects Docker Compose and the applications running on the host in the same way.

## Port topology

Each database runs in its own container. The internal PostgreSQL port is always `5432`; on the host
they are published on different ports to avoid conflicts:

```
host:5433  ──►  postgres-clientes:5432    (clientes_db)
host:5434  ──►  postgres-cuentas:5432     (cuentas_db)
```

- Inside the Docker network, services use the service name and internal port:
  `jdbc:postgresql://postgres-clientes:5432/clientes_db`.
- From the host (IDE, DataGrip, DBeaver, `psql`), use the published port:
  `jdbc:postgresql://localhost:5433/clientes_db`.
- Port `5432` is intentionally left free for a native PostgreSQL installation on the machine.

`DB_CLIENTES_PORT` and `DB_CUENTAS_PORT` therefore mean "database address on the host". When the
services run in Docker, Compose overrides those values with the internal port and service name.

## Quick start with Docker Compose

Requirements: Docker Desktop or Docker Engine, and free ports `8081`, `8082`, `5433` and `5434`.

```bash
cp .env.example .env        # PowerShell: Copy-Item .env.example .env
docker compose up --build
# or in the background
docker compose up -d --build
```

```bash
docker compose ps           # databases should be "healthy" and applications "running"
```

Health checks:

```bash
curl http://localhost:8081/actuator/health
curl http://localhost:8082/actuator/health
```

Interactive API documentation is available while the services are running:

- msa-clientes: <http://localhost:8081/swagger-ui.html>
- msa-cuentas: <http://localhost:8082/swagger-ui.html>

The OpenAPI JSON is exposed at `/v3/api-docs` on each service.

Stop the environment:

```bash
docker compose down         # removes containers and network, keeps volumes
docker compose down -v      # also removes volumes and data
```

## Local development

Requirements: JDK 21. The Maven Wrapper downloads Maven itself. Run only the databases in Docker
and both services on the host:

```bash
cp .env.example .env
docker compose up -d postgres-clientes postgres-cuentas
```

```bash
cd msa-clientes
./mvnw spring-boot:run      # http://localhost:8081

cd msa-cuentas
./mvnw spring-boot:run      # http://localhost:8082
```

In this mode, `msa-clientes` reaches `msa-cuentas` at `http://localhost:8082` (configurable with
`CUENTAS_BASE_URL`).

Hibernate creates and updates the schema on startup (`ddl-auto: update`). This is a development
convenience, not a production migration strategy. See [Known limitations](#known-limitations-and-next-steps).

## Sample data (optional)

`BaseDatos.sql` is optional: Hibernate creates the tables when the services start. The script
creates the databases and tables if they are missing and loads 10 customers, 20 accounts and 70
movements. It assumes the defaults from `.env.example` (`banco`/`banco`, `clientes_db` and
`cuentas_db`).

From the repository root:

```bash
docker compose exec -T -e PGPASSWORD=banco postgres-clientes \
  psql -U banco -d postgres -f - < BaseDatos.sql
```

The script connects to `postgres-clientes:5432` and `postgres-cuentas:5432` through the Compose
network, which is why it runs from the `postgres-clientes` container. The inserts are not
idempotent: to load the data again, reset the volumes with `docker compose down -v` and bring the
databases up again.

## API overview

A Postman collection is included at `banco.postman_collection.json`. It chains the requests and
stores the returned `clientId` and `numeroCuenta` as collection variables.

### msa-clientes (`http://localhost:8081`)

| Method | Path | Description |
|---|---|---|
| POST | `/clientes` | Create a customer. Asynchronously opens their checking account in `msa-cuentas` |
| GET | `/clientes` | Paginated customer list (`page`, `size`) |
| GET | `/clientes/{clientId}` | Get a customer by business identifier |
| PUT | `/clientes/{clientId}` | Replace all customer data |
| PATCH | `/clientes/{clientId}` | Partially update customer data |
| DELETE | `/clientes/{clientId}` | Logical deletion: customer becomes `INACTIVO` and active accounts are deactivated asynchronously |

### msa-cuentas (`http://localhost:8082`)

| Method | Path | Description |
|---|---|---|
| POST | `/cuentas` | Create an account. Verifies in `msa-clientes` that the customer exists and is active. Also consumed by `msa-clientes` |
| GET | `/cuentas` | Paginated account list, optional `clienteId` filter |
| GET | `/cuentas/{accountNumber}` | Get an account by account number |
| PUT | `/cuentas/{accountNumber}` | Update account type and status, not the balance |
| PATCH | `/cuentas/{accountNumber}` | Partially update account type and/or status |
| PATCH | `/cuentas?clienteId=...` | Bulk update the status of a customer's active accounts. Consumed by `msa-clientes` on customer deactivation |
| POST | `/movimientos` | Register a movement and update the account balance |
| GET | `/movimientos` | Paginated movement list, optional `cuenta` filter |
| GET | `/movimientos/{id}` | Get a movement |
| PUT | `/movimientos/{id}` | Update movement date and reference |
| GET | `/reportes` | Account statement for a customer and date range (`cliente`, `fechaInicio`, `fechaFin`, `YYYY-MM-DD`, inclusive by full day) |

### Business rules

- A customer is created as `ACTIVO` with a server-generated `clientId` and a BCrypt password hash.
- Account creation requires the customer to exist and be `ACTIVO` in `msa-clientes`.
- Movements are only allowed on `ACTIVA` accounts.
- `tipoMovimiento` (`INGRESO`/`EGRESO`) must match the sign of `valor`; zero is invalid.
- An outgoing movement cannot leave the balance below zero. The request fails with `422` and the
  balance is not modified.
- The balance update and the movement insert happen in the same transaction.
- Accounting data (account, type, value, resulting balance) is immutable; only the date and
  reference of a movement can be updated.
- Customer deletion is logical, so accounts and movements keep their owner.
- The statement returns only accounts with movements in the requested range, grouped by account,
  with the current balance.

### Error format

Business and validation errors use `ProblemDetail` (RFC 7807) and include a stable `code` field:

```json
{
  "type": "about:blank",
  "title": "Unprocessable Content",
  "status": 422,
  "detail": "Saldo no disponible",
  "code": "SALDO_NO_DISPONIBLE"
}
```

Examples of codes: `IDENTIFICACION_DUPLICADA`, `CLIENTE_NO_ENCONTRADO`, `CLIENTE_INACTIVO`,
`CUENTA_NO_ACTIVA`, `TIPO_MOVIMIENTO_INVALIDO`, `SALDO_NO_DISPONIBLE`,
`MS_CLIENTES_NO_DISPONIBLE`.

## Design decisions and trade-offs

### Separate databases per service

There are no shared tables or cross-service foreign keys. `msa-cuentas` keeps a copy of the customer
data it needs (`clienteId`, name, identification) instead of joining across services. This keeps
each service independently deployable and makes ownership explicit.

### Synchronous validation, asynchronous side effects

When a decision depends on fresh customer data (opening an account, building a statement),
`msa-cuentas` calls `msa-clientes` synchronously. When the operation can be eventual (opening an
account after registration, deactivating accounts after a customer is deleted), `msa-clientes`
publishes an event. This avoids coupling the customer write to the availability of
`msa-cuentas`.

### Events after commit

Listeners use `@TransactionalEventListener(phase = AFTER_COMMIT)`. The notification is sent only
after the customer transaction commits, so `msa-cuentas` never receives an event for a customer that
does not exist yet.

### Balance concurrency

Movements use a pessimistic write lock on the account plus an optimistic `@Version`. Concurrent
movements on the same account are serialized and the balance update cannot be lost.

### Domain-owned rules

Entities expose business operations instead of setters: `Cuenta.abrir`, `aplicarMovimiento`,
`Cliente.desactivar` and `actualizarParcialmente`. Services orchestrate; the model protects its
invariants.

### Trade-offs

- **Fire-and-forget events:** if `msa-cuentas` is unavailable when a customer is created, the account
  opening is logged but not retried. A transactional outbox would be the next step.
- **No authentication yet:** passwords are hashed with BCrypt, but there is no login or
  authorization. The API is designed to be secured before production use.
- **No idempotency:** `POST /movimientos` does not accept an idempotency key, so a retried request
  could register the movement twice.
- **Schema management:** Hibernate `ddl-auto: update` is convenient for development but not a
  production migration strategy.
- **No observability yet:** Actuator health endpoints are exposed, but there are no metrics or
  distributed traces.

## Tests

Unit tests:

```bash
cd msa-clientes
./mvnw test -Dtest=ClienteTest
```

Integration tests:

```bash
cd msa-cuentas
./mvnw test -Dtest=CuentaMovimientoIntegrationTest
```

All tests:

```bash
cd msa-clientes && ./mvnw test
cd msa-cuentas  && ./mvnw test
```

Integration tests use **Testcontainers** with a real PostgreSQL container, so Docker must be
running. The suite covers:

- customer lifecycle, duplicate identification and validation errors;
- account balance rules: income, outcome, insufficient balance and zero-value movements;
- movement validation: type/sign mismatch, inactive accounts and immutable accounting data;
- account statements grouped by account;
- HTTP error mapping for `400`, `404`, `409` and `422`.

The account-movement integration flow creates an account, registers a movement, verifies the
persisted balance and checks that a rejected movement leaves the balance untouched.

## Continuous integration

The [CI workflow](.github/workflows/ci.yml) builds and tests both services on every push to `main`
and on every pull request. It uses JDK 21, the Maven Wrapper and Testcontainers, so the integration
tests run against a real PostgreSQL container. Results are available in
[GitHub Actions](https://github.com/Jefersson7/banco-msa/actions).

## Project structure

```
banco-msa/
├── docker-compose.yml           # one database per service
├── BaseDatos.sql                # schema and sample data for both databases
├── .env.example                 # example credentials (the real .env is not versioned)
├── banco.postman_collection.json
├── msa-clientes/                # com.bank.clientes
│   └── src/main/java/com/bank/clientes/
│       ├── model/               # Persona, Cliente, DatosPersona, EstadoCliente
│       ├── repository/          # ClientRepository
│       ├── dto/                 # requests and responses
│       ├── service/             # ClientService
│       ├── controller/          # ClientController
│       ├── exception/           # BusinessRuleException, GlobalExceptionHandler
│       ├── security/            # PasswordHasher (BCrypt)
│       ├── notification/        # AccountNotifier (asynchronous HTTP client)
│       └── event/               # domain events and listeners
└── msa-cuentas/                 # com.bank.cuentas
    └── src/main/java/com/bank/cuentas/
        ├── model/               # Cuenta, Movimiento, TipoCuenta, EstadoCuenta
        ├── repository/          # AccountRepository, MovementRepository
        ├── dto/                 # requests and responses
        ├── service/             # AccountService, MovementService, ReporteService
        ├── controller/          # AccountController, MovementController, ReporteController
        ├── integration/         # ClientGateway (HTTP client for msa-clientes)
        └── exception/           # BusinessRuleException, GlobalExceptionHandler
```

## Known limitations and next steps

- Add authentication and authorization (JWT or OAuth2) and protect service-to-service calls.
- Replace fire-and-forget events with a transactional outbox and retries.
- Add idempotency keys for movement creation.
- Introduce Flyway or Liquibase and switch to `ddl-auto: validate`.
- Add metrics and distributed tracing (Micrometer, OpenTelemetry).
- Add a frontend or API consumer if the project needs a full-stack demo.

These are deliberate scope boundaries, not hidden gaps.

## License

MIT. See [LICENSE](LICENSE).
