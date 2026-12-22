# AI Agent Project Context Guide (AGENTS.md)

This document provides architectural context, coding standards, domain vocabulary, and conventions for AI assistants working on this project. Always read this file at the start of a session.

---

## 1. Project Overview
- **Name**: Pix Automático — Authorization Architecture Solution (Payer PSP)
- **Domain**: Pix Automático Recurring Authorization (Consent) & Cancellation (Payer PSP perspective only; no payment scheduling, payment instruction, or settlement).
- **Summary**: CQRS + Transactional Outbox reference architecture composed of 3 reusable Java 25 libraries (`pix-automatico-domain`, `pix-automatico-command`, `pix-automatico-query`), 3 Spring Boot 4 microservices (`authorization-api`, `command-service`, `query-service`), a hexagonal Python 3.12 AWS Lambda Outbox Dispatcher (`dispatcher-lambda`), and a Receiver PSP Simulator (`receiver-simulator`), all orchestrated locally on LocalStack via a single `docker compose up --build` command.

## 2. Tech Stack & Dependencies
- **Language & Runtime**: Java 25 (`temurin-25.0.5+8.0.LTS`) and Python 3.12+.
- **Framework**: Spring Boot `4.1.1` (`spring-boot-starter-webmvc`, Jackson 3 `tools.jackson.databind.json.JsonMapper`).
- **Database**: Amazon DynamoDB (`software.amazon.awssdk:dynamodb`, DynamoDB Streams `NEW_IMAGE`, TTL).
- **Message Broker & Analytics**: Amazon SQS (`io.awspring.cloud:spring-cloud-aws-starter-sqs:4.2.1`), Amazon Kinesis Data Firehose, and Amazon S3.
- **Local Cloud Emulation**: LocalStack pinned to `localstack/localstack:4.12.0` (does not require `LOCALSTACK_AUTH_TOKEN`).
- **Quality & Testing**: JUnit 5, AssertJ, Mockito, JaCoCo `0.8.14` (`0.90` minimum line coverage enforced per module), Testcontainers `2.0.x`, `pytest`, `pytest-cov`, `moto`, `ruff`, `mypy --strict`, `k6`.

## 3. Architecture Design
- **Core Style**: Tactical DDD + Hexagonal Architecture (Ports & Adapters) + Physical CQRS + Transactional Outbox.
- **Dependency Flow**:
  - `pix-automatico-domain`: Zero framework dependencies.
  - `pix-automatico-command` -> `pix-automatico-domain` + AWS SDK DynamoDB + Jackson 3.
  - `pix-automatico-query` -> `pix-automatico-domain` + AWS SDK DynamoDB.
  - `command-service` -> `pix-automatico-domain` + `pix-automatico-command`.
  - `query-service` -> `pix-automatico-domain` + `pix-automatico-query`.
  - `authorization-api` -> `pix-automatico-domain` ONLY (never touches DynamoDB directly; communicates with `command-service` and `query-service` exclusively via HTTP `RestClient`).

### Bounded Contexts & Tables
- **Authorization State (`pix-authorizations-state`)**: Source-of-truth state machine (`PK = recurrenceUuid`, `SK = requestId` [`SC...` for Journey 1, `IS...` generated per QR Code scan and for internal products; `recurrenceId` is a plain attribute], GSI `gsi-payer-status` with `PK = payerDocument`, `SK = status#recurrenceUuid#requestId`, and sparse GSI `gsi-status-expiration` with `PK = status` [`S`], `SK = requestExpiresAtEpochMillis` [`N`]).
- **Authorization Outbox & Idempotency (`pix-authorization-events`)**: Transactional event log (`PK = recurrenceUuid`, `SK = idempotencyKey`, 7-day `ttl`, DynamoDB Streams `NEW_IMAGE`).

---

## 4. Directory Structure Layout
```
pix-automatico-architecture-solution/
├── pom.xml                        # Maven aggregator (enforces JaCoCo >= 90% across all Java modules)
├── pix-automatico-domain/         # Pure domain library (AggregateRoot, VOs, DeterministicUuid, Ports)
├── pix-automatico-command/        # Write library (Use Cases, TransactWriteItems UoW, OutboundMessageFactory)
├── pix-automatico-query/          # Read library (QueryService, Projections, DynamoDB QueryProvider)
├── command-service/               # Spring Boot 4 internal write API (:8081)
├── query-service/                 # Spring Boot 4 internal read API (:8082)
├── authorization-api/             # Spring Boot 4 public REST (:8080) + SQS inbound listeners
├── dispatcher-lambda/             # Hexagonal Python 3.12 Lambda (Streams -> SQS / Firehose S3 / DLQ)
├── receiver-simulator/            # Receiver PSP SQS stimulus producer & outbound consumer (:8090)
├── infra/localstack/init/ready.d/ # Automated awslocal provisioning scripts (01..04)
├── openapi/                       # OpenAPI 3.0.3 specification (pix-automatico-openapi.yaml)
├── postman/                       # Automated Postman collection (32 requests)
├── scripts/demo.sh                # Automated E2E demonstration script
└── k6/load-test.js                # Performance benchmark (p95 < 300ms)
```

## 5. Coding Conventions
- **Language Rule Reference**: `java-conventions`, `python-conventions`, and `software-development-workflow`.
- **Naming Standard**:
  - **CRITICAL DOMAIN CONSTRAINT**: Never use legacy interbank layout codes (`PAIN009`, `PAIN011`, `PAIN012`) in class names, variables, endpoints, queue names, or JSON payloads. Use `AuthorizationRequest`, `AuthorizationCancellation`, and `AuthorizationResponse`.
  - Processing dates are stored and transmitted strictly as flat ISO-8601 UTC fields (`recurrenceCreatedAt`, `requestCreatedAt`, `requestExpiresAt`, `updatedAt`, `authorizedAt`, `canceledAt`), never as lists of status codes.
- **Object Calisthenics & Control Flow**: No `else` keyword in production code; enforce guard clauses, fail-early validation in Value Object canonical constructors, immutable `record` VOs/DTOs, and zero public setters on aggregates.
- **Security**: Always mask CPF/CNPJ and bank account numbers in logs via `LogMasker`. Run all containers as non-root UID/GID `10001:10001` (`nologin`), with custom Headless JRE 25 built via `jlink` (stripped of native GUI/AWT libraries), Spring Boot 4 layered extraction (`jarmode=tools`), immutable `root:root` (`0555`/`0444`) application artifacts, `read_only: true` root filesystem, `tmpfs` on `/tmp`, `cap_drop: ["ALL"]`, and `security_opt: ["no-new-privileges:true"]`.

## 6. Design Patterns In Use
- **Facade**: `DynamoDbCommandUnitOfWork` encapsulates `TransactWriteItems`, optimistic locking (`version`), and race-safe idempotent replay (`201 Created` on matching SHA-256 `payloadHash`, `422` on mismatch).
- **Factory**: `Authorization.receiveRequest`, `Authorization.scanQrCode`, `Authorization.existing`, `OutboundMessageFactory`, `DeterministicUuid`.
- **Strategy**: `RoutingPolicy` in `dispatcher-lambda` resolving operational SQS queues vs. analytical Firehose delivery; `JourneyType` validation rules.
- **Adapter**: SQS inbound listeners and `RestClient` HTTP adapters in `authorization-api`; DynamoDB providers in `command`/`query` libs; Boto3 SQS/Firehose/DLQ publishers in `dispatcher-lambda`.
- **State**: `sealed interface AuthorizationState` (`PendingState`, `ConfirmationDispatchedState`, `ConfirmedState`, `RejectedState`, `CanceledState`, `ExpiredState`) encapsulates all lifecycle rules and transitions inside `pix-automatico-domain` via `AuthorizationState.of(status, confirmationStatusInformationId)`, keeping `AuthorizationStatus` (`enum`) strictly as the persisted/boundary status code.

## 7. Testing Standards
- **Coverage SLA**: Strictly **≥ 90%** unit test coverage in every Java module (`./mvnw verify`) and in Python (`pytest --cov=dispatcher --cov-fail-under=90`). Never lower thresholds or exclude business classes.
- **Unit Test Runners**: JUnit 5 + Mockito + AssertJ (Java); `pytest` + `moto` (Python).
- **Integration Tests**: `*IT.java` executed via `./mvnw verify -Pit` using Testcontainers `localstack/localstack:4.12.0`.

## 8. API Specifications
- **Public REST**: `/v1/...` on `authorization-api` (`:8080`). All `/v1/...` endpoints require the **`X-Product-Type`** header (`PIX_AUTOMATICO`, `DDA`, `SEGURO`, `EMPRESTIMO`), and all `POST` endpoints require the `Idempotency-Key` header (`X-Idempotent-Replay: true|false`):
  - `GET /v1/payers/{payerDocument}/authorizations?status=...` (`200 OK`, scoped by `X-Product-Type`)
  - `GET /v1/authorizations/{recurrenceId}` (`200 OK`, scoped by `X-Product-Type`)
  - `POST /v1/authorizations` (`201 Created`, DTO `AuthorizationRequest` validated dynamically by product via `@GroupSequenceProvider` + `DefaultGroupSequenceProvider`; creates `PENDING` for `PIX_AUTOMATICO` and already active `CONFIRMED` without outbound SQS for internal bank products `DDA`, `SEGURO`, `EMPRESTIMO`)
  - `GET /v1/authorizations/{recurrenceId}?requestId=` (optional `requestId` returns the exact row; without it the canonical row is returned)
  - `POST /v1/authorizations/{recurrenceId}/confirm` (`200 OK`, **mandatory** `"requestId"` (`SC...`/`IS...`) + `"journey": 1|2|3|4` in JSON body)
  - `POST /v1/authorizations/{recurrenceId}/reject` (`200 OK`, **mandatory** `"requestId"` (`SC...`) + `"journey": 1` + `"rejectionReason": "AP13"|"AP14"`)
- **Row Invariants per Recurrence**: only ONE Journey 1 solicitation may be `PENDING` (new ones are rejected with `AM05` until the receiver cancels the previous one; history rows are preserved); QR Code journeys keep a **single row** — each re-scan generates a new `IS...` and `DynamoDbCommandUnitOfWork` performs `Delete(old IS) + Put(new IS) + Outbox event` in one `TransactWriteItems`; only ONE contract may become `CONFIRMED`, and a pending J1 is canceled by the receiver (`SLCR` + optional `requestId` in `cancellation-request-inbound`) when another journey is activated (simulated by `receiver-simulator`).
  - `POST /v1/authorizations/{recurrenceId}/cancel` (`200 OK`, returns `404` if missing, `200` idempotent no-op if already `CANCELED`, `409` if `REJECTED`/`EXPIRED`; routes via `AuthorizationCommandUseCaseFactory`)
- **Scheduled Expiration Job**: No public/internal HTTP expiration endpoint exists; `PendingAuthorizationExpirationScheduler` in `command-service` (`@Scheduled` via `pix.jobs.expiration.*`) periodically queries `gsi-status-expiration` and expires overdue `PENDING` authorizations atomically (idempotency key = UUID v3 of `EXPIRATION#{recurrenceId}`).
- **Error Standard**: RFC 7807 (`application/problem+json`) with HTTP `400`, `404`, `409`, and `422`. Request body DTOs (`@Valid @RequestBody`) in `authorization-api` and `command-service` use Jakarta Bean Validation for simple field constraints and return `violations: [{ "field", "message" }]` on `MethodArgumentNotValidException` (never use Bean Validation in `pix-automatico-domain`, `pix-automatico-command`, `pix-automatico-query`, or on `@PathVariable`/`@RequestParam`/`@RequestHeader`).
- **Deterministic Keys**: `UUID.nameUUIDFromBytes` (UUID v3) converts `recurrenceId` -> `recurrenceUuid` and `branch:accountNumber` -> `accountUuid`. Composite idempotency keys containing `#` (`EXPIRATION#...`, `ACK#...`) are always normalized to UUID v3 via `IdempotencyKey.fromComposite`.
- **Event Story / Data Mesh**: every outbox event stores a full `stateSnapshot`; the dispatcher flattens it at the JSON root sent to Firehose/S3 next to `eventType`. `receiverAckStatus` no longer exists — receiver awareness is modeled as events: `AUTHORIZATION_CONFIRMATION_SENT` (state stays `PENDING`), `AUTHORIZATION_CONFIRMED`/`AUTHORIZATION_REJECTED_BY_RECEIVER` (receiver response), `AUTHORIZATION_CANCELED_BY_PAYER`, `CANCELLATION_ACKNOWLEDGED_BY_RECEIVER`, `CANCELLATION_RESENT_TO_RECEIVER`, `AUTHORIZATION_CANCELED_BY_RECEIVER`, `RECEIVER_CANCELLATION_REJECTED`.

## 9. Domain Vocabulary (Ubiquitous Language)
- **`Authorization`**: Aggregate Root representing a payer's recurring Pix Automático consent mandate.
- **`RecurrenceId`**: 29-char identifier (`RR` or `RN` + 8-char ISPB + `yyyyMMdd` + 11 alphanumeric chars).
- **`RequestId` / `CancellationId` / `StatusInformationId`**: 29-char message identifiers (`SC...`, `IC...`, `IS...`) used as `idempotencyKey` in asynchronous SQS flows.
- **`JourneyType`**: `JOURNEY_1` (async inbound request from Receiver PSP) vs. `JOURNEY_2`, `JOURNEY_3`, `JOURNEY_4` (QR Code flows without `requestId`, supporting re-scan updates while `PENDING`).
- **`MandateStatus`**: `PDNG` (pending user decision), `CFDB` (confirmed by payer), `CCLD` (canceled).

## 10. Common Pitfalls & Spring Boot 4 / Jackson 3 Notes
- **Spring Boot 4 Modular Starters**: `RestClient.Builder` auto-configuration was extracted into `org.springframework.boot:spring-boot-starter-restclient` (`spring-boot-restclient`). Always declare `spring-boot-starter-restclient` in compile scope whenever production beans inject `RestClient.Builder` (not just test starters).
- **Spring Boot 4 Test Slices**: `@WebMvcTest` lives in `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`; `@MockitoBean` lives in `org.springframework.test.context.bean.override.mockito.MockitoBean`.
- **Jackson 3**: Auto-configured mapper is `tools.jackson.databind.json.JsonMapper` (`tools.jackson.core:jackson-databind`), and `FAIL_ON_NULL_FOR_PRIMITIVES` is enabled by default — prefer boxed `Boolean`/`Integer` in external JSON DTOs where fields may be omitted.
- **LocalStack Image Pinning**: Always keep `localstack/localstack:4.12.0`; `localstack:latest` requires an auth token.
- **Test Documents**: Domain enforces strict Modulo-11 check digits for CPF and numeric/alphanumeric CNPJ (e.g., valid CPFs `52998224725`, `11144477735`; valid CNPJs `11222333000181`, `11444777000161`).

## 11. Workflow: How to Add a New Feature
1. Follow `software-development-workflow`: plan first in `docs/PLANEJAMENTO.md` (git-ignored) and wait for explicit user approval.
2. Write failing tests first (TDD: Red -> Green -> Refactor).
3. Implement domain logic in `pix-automatico-domain`, write/read use cases in `pix-automatico-command` / `pix-automatico-query`, and thin adapters in the services.
4. Run `./mvnw verify`, `./mvnw verify -Pit`, `ruff check`, `mypy --strict`, and `pytest --cov=dispatcher --cov-fail-under=90`.
5. Verify E2E with `docker compose up --build -d` and `./scripts/demo.sh`.
6. Update `README.md` and `AGENTS.md`.

