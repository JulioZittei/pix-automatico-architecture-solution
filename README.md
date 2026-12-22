# Pix Automático — Solução de Arquitetura de Autorização (PSP Pagador)

Solução de referência 100% executável localmente (`docker compose up --build`) para o ciclo de vida de **Autorização (Consentimento) e Cancelamento do Pix Automático** pelo lado do **PSP Pagador**. Implementa **CQRS**, **DDD Tático**, **3 bibliotecas Java reutilizáveis**, **Transactional Outbox no DynamoDB (`TransactWriteItems`)**, **DynamoDB Streams**, **AWS Lambda Dispatcher em Python** (roteando para filas SQS operacionais, Data Lake S3 via Kinesis Firehose e DLQ) e um **Simulador do PSP Recebedor**.

## Sumário
- [Visão Geral](#visão-geral)
- [Stack Tecnológica](#stack-tecnológica)
- [Arquitetura](#arquitetura)
- [Primeiros Passos](#primeiros-passos)
- [Variáveis de Ambiente](#variáveis-de-ambiente)
- [Executando Localmente](#executando-localmente)
- [Documentação da API e Mensageria](#documentação-da-api-e-mensageria)
- [Testes e Cobertura](#testes-e-cobertura)
- [Implantação](#implantação)

---

## Visão Geral

Esta aplicação modela exclusivamente o domínio de **autorização recorrente (consentimento) e cancelamento** do Pix Automático sob a perspectiva da instituição detentora da conta do pagador (sem instrução de pagamento ou liquidação). A mensageria interbancária é representada em JSON sobre filas Amazon SQS com semântica de negócio limpa e desacoplada de códigos legados de layout.

### Principais Funcionalidades
- **Jornada 1 (Assíncrona via SQS + Decisão via REST)**: Recepção da solicitação de autorização em `authorization-request-inbound`, validação das regras de domínio e dígitos verificadores de CPF/CNPJ (numérico e alfanumérico), persistência atômica `PENDING` + resposta `PDNG`, confirmação (`POST /v1/authorizations/{recurrenceId}/confirm` com `journey: 1`, `200 OK`) ou rejeição (`POST /v1/authorizations/{recurrenceId}/reject` com `journey: 1` e `AP13`/`AP14`, `200 OK`) pelo pagador, e resposta do PSP Recebedor: a confirmação do pagador registra `AUTHORIZATION_CONFIRMATION_SENT` mantendo `PENDING`; somente o aceite do recebedor transiciona para `CONFIRMED` (`AUTHORIZATION_CONFIRMED`), e a rejeição para `REJECTED` (`AUTHORIZATION_REJECTED_BY_RECEIVER`).
- **Jornadas 2, 3 e 4 (QR Code via REST)**: Leitura simulada de QR Code sem `requestId` (`POST /v1/authorizations` com `"journey": 2|3|4` no payload, `201 Created`), criando recorrência `PENDING` ou atualizando seus dados caso ainda esteja `PENDING` (retornando `409 Conflict` se já finalizada/ativa), seguida da efetivação unificada sem pagamento (`POST /v1/authorizations/{recurrenceId}/confirm` com `"journey": 2|3|4`, `200 OK`).
- **Cancelamento Bidirecional e Idempotente**: Cancelamento solicitado pelo pagador via `POST /v1/authorizations/{recurrenceId}/cancel` (`200 OK` na transição inicial e `200 OK` idempotente caso já esteja `CANCELED`; `404 Not Found` se inexistente) ou recebido do PSP Recebedor via `cancellation-request-inbound` (respondendo `CCLD` ou rejeição `MD01`/`AP02`/`AP10` em `authorization-response-outbound`).
- **Expiração Automática via Job Agendado**: `PendingAuthorizationExpirationScheduler` no `command-service` consulta periodicamente o GSI esparso `gsi-status-expiration` (`status = PENDING` e `requestExpiresAtEpochMillis <= now`) e transiciona autorizações vencidas para `EXPIRED` de forma transacional e idempotente (chave de idempotência = UUID v3 determinístico de `EXPIRATION#{recurrenceId}`).
- **Idempotência Forte com Snapshot SHA-256**: Retries com a mesma `Idempotency-Key` e mesmo payload SHA-256 retornam o snapshot original (`201 Created` para criação/atualização de QR Code e `200 OK` para ações de estado, com header `X-Idempotent-Replay: true`), enquanto payloads divergentes para a mesma chave retornam `422 Unprocessable Content`.
- **Transactional Outbox + Dispatcher Fan-Out**: Escrita transacional (`TransactWriteItems`) nas tabelas `pix-authorizations-state` e `pix-authorization-events` (com TTL de 7 dias e DynamoDB Streams `NEW_IMAGE`), acionando a Lambda Python que roteia eventos operacionais para SQS e eventos analíticos para Kinesis Firehose → S3 particionado (`YYYY/MM/DD`), com suporte a falha parcial (`batchItemFailures`) e DLQ (`authorization-dlq`).

---

## Stack Tecnológica

| Categoria | Tecnologia | Finalidade | Versão |
|---|---|---|---|
| Linguagem (Core & APIs) | Java | Bibliotecas de domínio/CQRS e microsserviços | 25 LTS |
| Framework Backend | Spring Boot | Web MVC, Actuator, ProblemDetail (RFC 7807), RestClient | 4.1.1 |
| Mensageria Java | Spring Cloud AWS + AWS SDK v2 | `@SqsListener`, `SqsOperations` e `DynamoDbClient` | 4.2.1 / 2.57.x |
| Linguagem (Serverless & Simulador) | Python | AWS Lambda Dispatcher hexagonal e Simulador PSP Recebedor | 3.12+ |
| Banco de Dados & Outbox | Amazon DynamoDB + Streams | Máquina de estados (`PK`/`SK` UUID v3) e Outbox transacional | LocalStack 4.12.0 |
| Analytics / Data Lake | Amazon Kinesis Firehose + S3 | Entrega contínua de eventos JSON particionados por data | LocalStack 4.12.0 |
| Qualidade & Testes | JUnit 5, JaCoCo, Testcontainers, pytest, moto, Ruff, mypy, k6 | Cobertura mínima ≥ 90%, integração e carga (`p95 < 300ms`) | Últimas estáveis |

---

## Arquitetura

![Arquitetura Pix Automático (PSP Pagador) — CQRS + Transactional Outbox](assets/arquitetura-pix-automatico-cqrs.png)

A solução combina **Arquitetura Hexagonal (Ports & Adapters)**, **DDD Tático** (Rich Domain Model, Value Objects imutáveis em `record`, Aggregate Root sem setters públicos, Repositórios orientados a coleção) e **CQRS físico** apoiado por **3 bibliotecas Maven independentes**:

### Bibliotecas e Contextos
- **`pix-automatico-domain`**: Domínio puro (zero dependências de frameworks). Contém o agregado `Authorization`, eventos de domínio, Value Objects auto-validados (`RecurrenceId`, `RequestId`, `Document`, `Money`, `CollectionDates`, `PayerAccount`, etc.), interfaces `Authorizations` / `AuthorizationEvents` e `DeterministicUuid` (`UUID.nameUUIDFromBytes`).
- **`pix-automatico-command`**: Casos de uso de escrita, `PayloadHasher` (SHA-256 canônico), `DynamoDbCommandUnitOfWork` (`TransactWriteItems` + replay idempotente seguro contra condições de corrida), assemblers/disassemblers, `OutboundMessageFactory` e `LogMasker` (mascaramento de CPF/CNPJ/conta).
- **`pix-automatico-query`**: Casos de uso de leitura (`AuthorizationQueryService`) e `AuthorizationsQueryProvider` (leituras por PK `recurrenceUuid`, `GetItem` direto `recurrenceUuid + recurrenceId` e listagem via GSI `gsi-payer-status`).
- **`authorization-api` (Porta `8080`)**: Porta de entrada pública (REST `/v1/...` + 3 listeners SQS inbound). Não acessa o DynamoDB diretamente; orquestra chamadas HTTP para `command-service` e `query-service`.
- **`command-service` (Porta `8081`)**: Serviço CQRS de escrita (`/internal/v1/commands/...`).
- **`query-service` (Porta `8082`)**: Serviço CQRS de leitura (`/internal/v1/queries/...`).
- **`dispatcher-lambda` (Python)**: Consumidor hexagonal do DynamoDB Streams de `pix-authorization-events`.
- **`receiver-simulator` (Porta `8090`)**: Simulador do PSP Recebedor (injeta estímulos SQS inbound, consome filas SQS outbound e envia aceite automático para `CFDB` e para solicitações de cancelamento do pagador).

### Modelagem DynamoDB (Chaves UUID Determinísticas)
1. **`pix-authorizations-state` (Fonte da Verdade / Máquina de Estados)**
   - **PK (`recurrenceUuid`)**: `UUID.nameUUIDFromBytes` de `recurrenceId`.
   - **SK (`requestId`)**: `SC...` (solicitação da Jornada 1) ou `IS...` (`StatusInformationId` gerado a cada leitura de QR Code nas Jornadas 2–4 e na criação de `DDA`/`SEGURO`/`EMPRESTIMO`). `recurrenceId` e `accountUuid` são atributos comuns.
   - **Regras de linhas por recorrência**:
     - **Jornada 1**: apenas **uma** solicitação `PENDING` por vez. Nova solicitação enquanto houver outra pendente/ativa é rejeitada com `AM05`; após o recebedor cancelar a anterior, a nova é inserida como outra linha (histórico preservado).
     - **QR Code**: **linha única**. Cada releitura gera um novo `IS...` e o `DynamoDbCommandUnitOfWork` faz `Delete(IS antigo) + Put(IS novo) + evento Outbox` em um único `TransactWriteItems`; cada leitura alimenta o Data Mesh.
     - Apenas um contrato pode ser ativado (`CONFIRMED`). Se uma solicitação J1 estiver `PENDING` e outra jornada for ativada, o recebedor cancela a J1 (`SLCR` com `requestId`).
   - Sem `requestId`, a consulta retorna o item canônico da partição; com `?requestId=` retorna a linha exata (`GetItem` O(1)).
   - **Sem `receiverAckStatus`**: a ciência do recebedor é registrada como **evento**, não como coluna de estado.
   - **GSI (`gsi-payer-status`)**: PK = `payerDocument`, SK = `gsiStatusSortKey` (`"${status}#${recurrenceUuid}#${requestId}"`).
   - **GSI Esparso (`gsi-status-expiration`)**: PK = `status` (`S`), SK = `requestExpiresAtEpochMillis` (`N`) — indexa autorizações com prazo de expiração para varredura eficiente do job agendado.
2. **`pix-authorization-events` (Eventos / Outbox / Idempotência)**
   - **PK (`recurrenceUuid`)**: `UUID.nameUUIDFromBytes` de `recurrenceId`.
   - **SK (`idempotencyKey`)**: `requestId` (J1), `cancellationId`, `Idempotency-Key` (REST) ou UUID v3 determinístico para chaves compostas internas (`EXPIRATION#{recurrenceId}`, `ACK#{statusInformationId}`).
   - **`stateSnapshot`**: cada evento grava o snapshot completo das colunas do estado (inclusive em eventos sem mudança de estado e em rejeições).
   - **Recursos**: DynamoDB Streams (`NEW_IMAGE`) + TTL automático de 7 dias (`ttl`).

### Diagrama de Arquitetura (Mermaid)
```mermaid
flowchart LR
    REC["Simulador PSP Recebedor (:8090)"] -- "JSON inbound" --> QIN["SQS Inbound (3 filas + DLQs)"]
    QIN --> API["authorization-api (:8080)"]
    CLI["Cliente REST"] -- "HTTP + Idempotency-Key" --> API
    API -- "Commands (HTTP)" --> CMD["command-service (:8081)\n[domain + command libs]"]
    API -- "Queries (HTTP)" --> QRY["query-service (:8082)\n[domain + query libs]"]
    CMD -- "TransactWriteItems" --> DDB[("DynamoDB\n1. pix-authorizations-state\n2. pix-authorization-events")]
    QRY -- "Query / GetItem / GSI" --> DDB
    DDB -- "DynamoDB Streams (NEW_IMAGE)" --> LMB["dispatcher-lambda (Python 3.12)"]
    LMB --> QOUT["SQS Outbound"]
    LMB --> FH["Kinesis Firehose"] --> S3[("S3 Data Lake\nevents/YYYY/MM/DD/")]
    LMB -- "falha parcial" --> DLQ["SQS authorization-dlq"]
    QOUT --> REC
```

---

## Primeiros Passos

### Pré-requisitos
- **Docker** e **Docker Compose** (único requisito para subir e demonstrar toda a solução).
- Para desenvolvimento e execução local de testes fora do Docker: **JDK 25**, **Python 3.12+** e **k6**.

### Instalação
```bash
git clone <url-do-repositorio>
cd pix-automatico-architecture-solution
```

---

## Variáveis de Ambiente

| Variável | Descrição | Valor Padrão | Obrigatória |
|---|---|---|---|
| `SERVER_PORT` | Porta HTTP de cada serviço (`8080`, `8081`, `8082`, `8090`) | Varia por serviço | Não |
| `AWS_ENDPOINT_URL` | Endpoint AWS / LocalStack | `http://localhost:4566` | Não |
| `AWS_REGION` | Região AWS configurada nos clientes SDK | `us-east-1` | Não |
| `COMMAND_SERVICE_URL` | URL base do `command-service` consumida pelo `authorization-api` | `http://localhost:8081` | Não |
| `QUERY_SERVICE_URL` | URL base do `query-service` consumida pelo `authorization-api` | `http://localhost:8082` | Não |
| `DYNAMODB_STATE_TABLE` | Nome da tabela DynamoDB de máquina de estados | `pix-authorizations-state` | Não |
| `DYNAMODB_EVENTS_TABLE` | Nome da tabela DynamoDB de Outbox/idempotência | `pix-authorization-events` | Não |
| `EXPIRATION_JOB_ENABLED` | Habilita o job agendado de expiração de autorizações `PENDING` | `true` | Não |
| `EXPIRATION_JOB_FIXED_DELAY_MS` | Intervalo (`ms`) entre execuções do job de expiração no `command-service` | `30000` (`2000` no Docker Compose) | Não |
| `EXPIRATION_JOB_BATCH_SIZE` | Lote máximo de autorizações vencidas processadas por ciclo | `50` | Não |
| `AUTO_ACK_CFDB` | Habilita auto-ack de `CFDB` no `receiver-simulator` | `true` | Não |

---

## Executando Localmente

1. **Suba toda a infraestrutura, Lambda, microsserviços Java e simulador com um único comando**:
   ```bash
   docker compose up --build -d
   ```
   *(Ou utilize `make up`.)*

2. **Execute a demonstração automatizada de ponta a ponta (J1, J2 com releitura de QR Code + retry idempotente, J3, cancelamentos, job agendado de expiração, SQS outbound e S3 Data Lake)**:
   ```bash
   make demo
   ```
   *(Ou `./scripts/demo.sh`.)*

3. **Teste manualmente no Postman ou via OpenAPI (Swagger UI / Insomnia / Redoc) (opcional)**:
   - **OpenAPI 3.0.3**: Importe a especificação [openapi/pix-automatico-openapi.yaml](openapi/pix-automatico-openapi.yaml) no Swagger Editor, Postman, Insomnia ou Apidog.
   - **Postman Collection**: Importe a collection `postman/pix-automatico.postman_collection.json` no Postman (32 requisições organizadas nas pastas `00` a `06` com geração automática de `recurrenceId`, datas futuras e `Idempotency-Key` via Pre-request Scripts).

4. **Inspecione os Eventos Analíticos no Amazon S3 (opcional)**:
   Após a execução das transações ou do script de demonstração, os eventos de domínio e snapshots de estado são despachados pelo `dispatcher-lambda` via Kinesis Firehose para o bucket S3 `pix-automatico-analytics-lake`:
   ```bash
   # Listar todos os arquivos particionados no S3
   docker compose exec localstack awslocal s3 ls s3://pix-automatico-analytics-lake --recursive

   # Baixar e visualizar o JSON formatado de um arquivo específico
   docker compose exec localstack awslocal s3 cp \
     s3://pix-automatico-analytics-lake/<caminho-do-arquivo> - | jq
   ```

5. **Encerre o ambiente**:
   ```bash
   make down
   ```

---

## Documentação da API e Mensageria

### Resumo de Endpoints Públicos (`authorization-api` — `:8080`)
Todas as rotas `POST` exigem o header `Idempotency-Key` (máx. 64 caracteres). Erros seguem o padrão **RFC 7807 (`application/problem+json`)**.

| Método | Rota | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| `GET` | `/v1/payers/{payerDocument}/authorizations?status=PENDING` | Lista autorizações do pagador filtradas opcionalmente por status | `200 OK` | `400` |
| `GET` | `/v1/authorizations/{recurrenceId}?requestId=` | Consulta o item canônico da recorrência ou, com `requestId` (`SC...`/`IS...`), a linha exata | `200 OK` | `400`, `404` |
| `POST` | `/v1/authorizations` | Registra ou atualiza leitura de QR Code (`journey` ∈ `2, 3, 4` no payload) | `201 Created` | `400`, `409`, `422` |
| `POST` | `/v1/authorizations/{recurrenceId}/confirm` | Confirma/efetiva autorização `PENDING` (`requestId` obrigatório: `SC...` na J1 ou `IS...` da última leitura do QR Code; `journey` ∈ `1..4`) | `200 OK` | `400`, `404`, `409`, `422` |
| `POST` | `/v1/authorizations/{recurrenceId}/reject` | Rejeita solicitação `PENDING` (`requestId` `SC...` obrigatório, `journey: 1` e `AP13`/`AP14`) | `200 OK` | `400`, `404`, `409`, `422` |
| `POST` | `/v1/authorizations/{recurrenceId}/cancel` | Cancela autorização pelo pagador (`200 OK` idempotente se já `CANCELED`; `404` se inexistente) | `200 OK` | `400`, `404`, `409`, `422` |

### Exemplos de Payloads Públicos
- **Leitura de QR Code (`POST /v1/authorizations`)** — Header `Idempotency-Key: idem-qr-001`:
```json
{
  "journey": 2,
  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
  "recurrenceType": "RCUR",
  "frequency": "MNTH",
  "firstCollectionDate": "2026-06-01",
  "amount": 59.90,
  "creditor": {
    "name": "StreamPlus Entretenimento S.A.",
    "document": "11222333000181",
    "ispb": "12345678"
  },
  "payer": {
    "document": "52998224725",
    "branch": "0001",
    "accountNumber": "987654",
    "ispb": "87654321"
  },
  "contractNumber": "CT-2026-001",
  "description": "Plano Mensal"
}
```
- **Confirmação Unificada (`POST /v1/authorizations/{recurrenceId}/confirm`)** — Retorna `200 OK`:
```json
{
  "requestId": "IS8765432120260501QRSCAN0001",
  "journey": 2,
  "payerMunicipalityCode": "3550308"
}
```
- **Rejeição (`POST /v1/authorizations/{recurrenceId}/reject`)** — Retorna `200 OK`:
```json
{
  "requestId": "SC1234567820260501REQ00000001",
  "journey": 1,
  "rejectionReason": "AP13"
}
```
- **Response Body (`201 Created` em `/v1/authorizations` ou `200 OK` em `/confirm`, `/reject`, `/cancel`; header `X-Idempotent-Replay: false|true`)**:
```json
{
  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
  "recurrenceUuid": "a290b9a9-2437-3667-9c1d-4d0cb7305638",
  "accountUuid": "8411f16a-66b1-3c39-a772-975d241c695a",
  "requestId": "IS8765432120260501QRSCAN0001",
  "journey": 2,
  "status": "PENDING",
  "updatedAt": "2026-05-01T12:00:00Z"
}
```
- **Validação de Entrada (`@Valid @RequestBody` — Jakarta Bean Validation + RFC 7807)**:
  - Os corpos JSON (`@RequestBody`) de entrada nas APIs (`authorization-api` e `command-service`) são validados declarativamente via Jakarta Bean Validation (`@NotNull`, `@NotBlank`, `@Size`, `@Min`, `@Max`, `@DecimalMin`, `@Digits`, `@Pattern`, `@AssertTrue`), mantendo o domínio (`pix-automatico-domain`) 100% puro e livre de frameworks para invariantes ricas (Módulo-11 de CPF/CNPJ, exclusão mútua de valores e máquina de estados).
  - Em falhas de validação do `@RequestBody` (`400 Bad Request`), o `ProblemDetail` RFC 7807 inclui a lista `violations` sem expor valores sensíveis rejeitados:
```json
{
  "type": "https://anybank.com.br/problems/400",
  "title": "Invalid Request",
  "status": 400,
  "detail": "Request body validation failed",
  "violations": [
    {
      "field": "journey",
      "message": "must be between 2 and 4"
    }
  ]
}
```

### Filas SQS
- **Inbound** (`authorization-api`): `authorization-request-inbound`, `cancellation-request-inbound`, `authorization-response-inbound` (e respectivas `*-inbound-dlq`).
- **Outbound** (`dispatcher-lambda` → `receiver-simulator`): `authorization-response-outbound`, `cancellation-request-outbound` e `authorization-dlq`.

### Data Lake Analítico (Amazon S3 & Kinesis Firehose)
- **Bucket S3**: `s3://pix-automatico-analytics-lake`
- **Delivery Stream**: `pix-authorizations-analytics-stream` (DirectPut com buffer de 1 MB / 1 s)
- **Prefixo Particionado**: `events/!{timestamp:yyyy/MM/dd}/YYYY/MM/DD/HH/`
- **Formato**: JSON Lines (`.jsonl`), uma linha por evento, com **todas as colunas do estado achatadas na raiz** + `eventType` (nome do evento), `eventId`, `createdAt`, `partitionDate`, `idempotencyKey`, `outboundDestination` e `outboundMessage`. Consultando por `recurrenceId` ordenado por `createdAt` no Athena, conta-se a história completa da autorização: `AUTHORIZATION_REQUEST_ACCEPTED` → `AUTHORIZATION_CONFIRMATION_SENT` → `AUTHORIZATION_CONFIRMED` → `AUTHORIZATION_CANCELED_BY_PAYER` → `CANCELLATION_ACKNOWLEDGED_BY_RECEIVER` (ou `CANCELLATION_RESENT_TO_RECEIVER`, `AUTHORIZATION_CANCELED_BY_RECEIVER`, `RECEIVER_CANCELLATION_REJECTED`).
- **Comandos Úteis de Inspeção**:
  ```bash
  # Listar todos os arquivos entregues no Data Lake
  docker compose exec localstack awslocal s3 ls s3://pix-automatico-analytics-lake --recursive

  # Ler o conteúdo de um arquivo em tempo real formatado com jq
  docker compose exec localstack awslocal s3 cp \
    s3://pix-automatico-analytics-lake/<caminho-do-arquivo> - | jq
  ```

---

## Testes e Cobertura

### Testes Unitários (Meta Obrigatória ≥ 90% em todos os módulos)
```bash
# Todos os 6 módulos Java com verificação automática JaCoCo >= 90%
./mvnw verify

# Lambda Python com pytest-cov >= 90%, Ruff e mypy --strict
dispatcher-lambda/.venv/bin/pytest dispatcher-lambda/tests --cov=dispatcher --cov-fail-under=90
dispatcher-lambda/.venv/bin/ruff check dispatcher-lambda/src dispatcher-lambda/tests
dispatcher-lambda/.venv/bin/mypy --config-file dispatcher-lambda/pyproject.toml dispatcher-lambda/src dispatcher-lambda/tests
```

### Testes de Integração (Testcontainers + LocalStack)
```bash
./mvnw verify -Pit
```

### Testes de Performance (k6 — `p95 < 300ms`)
Com a stack rodando via `docker compose up -d`:
```bash
k6 run k6/load-test.js
```

### Relatórios de Cobertura
- Java (HTML): `<modulo>/target/site/jacoco/index.html`
- Python (Terminal): exibido diretamente com `--cov-report=term-missing`

---

## Implantação e Hardening de Containers

Todos os serviços utilizam builds **multi-stage em camadas** com **JRE 25 Headless customizada (`jlink`)**, sem bibliotecas nativas de interface gráfica (AWT/Swing/Splashscreen/Fontmanager) e com **hardening de segurança em runtime**:

- **JRE 25 Headless Customizada (`jlink`)**: Construída no estágio `builder` (`--strip-debug --no-man-pages --no-header-files --compress=zip-6`) e livre de bibliotecas nativas de GUI (`lib*awt*`, `libsplashscreen*`, `libjsound*`, `libfontmanager*`), executando com `-Djava.awt.headless=true` sobre imagem base mínima (`~57 MB` para a JRE e `~181–182 MB` de imagem total).
- **Extração em Camadas Spring Boot 4 (`jarmode=tools`)**: Os artefatos são extraídos e copiados em 4 camadas Docker independentes (`dependencies/`, `spring-boot-loader/`, `snapshot-dependencies/`, `application/`), maximizando o reaproveitamento de cache.
- **Multi-Stage Python (`receiver-simulator`)**: Virtualenv `/opt/venv` enxuto sem `pip`/`setuptools` e com poda de modelos `botocore` não utilizados (`~211 MB`).
- **Privilégio Mínimo e Imutabilidade**:
  - Execução sob usuário e grupo não-root com UID/GID fixo (`10001:10001`, shell `/sbin/nologin`).
  - Remoção do gerenciador de pacotes (`apk`) na imagem final dos microsserviços Java.
  - Binários e camadas da aplicação pertencentes a `root:root` com permissão `0555`/`0444` (somente leitura/execução para o usuário `10001`).
  - Filesystem raiz somente leitura (`read_only: true`), `tmpfs` restrito em `/tmp` (`rw,noexec,nosuid,nodev`), `cap_drop: ["ALL"]` e `security_opt: ["no-new-privileges:true"]`.

Para construir todas as imagens de produção localmente:
```bash
docker compose build
```

