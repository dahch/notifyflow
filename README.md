# NotifyFlow

> **Multi-tenant, event-driven notification engine.** Internal services and third-party platforms (Stripe, GitHub) publish domain events via REST or webhook; the system evaluates recursive condition trees stored as JSONB, renders templates, and dispatches through pluggable channel adapters — Email (SMTP/SendGrid/SES), Webhooks (HMAC-signed), Slack, Microsoft Teams, Discord, SMS (Twilio). Built on Kafka, PostgreSQL 16, and Redis.

---

## Table of Contents

- [Overview](#overview)
- [Architecture](#architecture)
- [Quick Start](#quick-start)
- [API Reference](#api-reference)
  - [Event Ingestion](#event-ingestion)
  - [Inbound Webhooks](#inbound-webhooks)
  - [Rules CRUD](#rules-crud)
  - [Channels CRUD](#channels-crud)
  - [Inbound Sources CRUD](#inbound-sources-crud)
  - [Notifications Log](#notifications-log)
  - [Metrics](#metrics)
  - [Health & Observability](#health--observability)
- [Condition System](#condition-system)
- [Resilience](#resilience)
- [Security](#security)
- [Prometheus Metrics](#prometheus-metrics)
- [Project Structure](#project-structure)
- [Environment Variables](#environment-variables)
- [Testing](#testing)
- [Deployment](#deployment)
- [Architecture Decisions (ADRs)](#architecture-decisions-adrs)
- [Tech Stack](#tech-stack)
- [License](#license)

---

## Overview

NotifyFlow is a **central nervous system for notifications**. Any system that can make an HTTP request can trigger notifications — your own backend services, Stripe payment events, GitHub repository activity. Events flow through Apache Kafka into a routing engine that evaluates configurable rules (recursive condition trees with 11 operators), renders templates, and dispatches via pluggable channel adapters.

**Who is it for?** SaaS platforms that need multi-tenant notification infrastructure, backend teams tired of wiring email/webhook logic into every service, and anyone who wants Stripe/GitHub webhooks to trigger Slack messages without writing a single adapter.

```
┌─────────────────────────────────────────────────────────────────────┐
│                        INBOUND — Event Sources                       │
│                                                                      │
│  Your services         Stripe / GitHub / Jira        CLI / cron      │
│  POST /api/v1/events   POST /api/v1/inbound/{plat}   (scheduled)     │
└───────────────────────────────┬──────────────────────────────────────┘
                                │
              ┌─────────────────▼──────────────────┐
              │        notifyflow-api (8080)         │
              │  • Auth (X-Api-Key / HMAC)           │
              │  • Schema validation                 │
              │  • Event normalization               │
              │  • Kafka produce                     │
              └─────────────────┬──────────────────┘
                                │  topic: domain.events
                     ┌──────────▼──────────┐
                     │   Apache Kafka       │
                     │  domain.events       │
                     │  notify.dlq          │
                     │  notify.scheduled    │
                     └──────────┬──────────┘
                                │  consumer group: notifyflow-processor
              ┌─────────────────▼──────────────────────────────┐
              │          notifyflow-processor (8081)            │
              │                                                 │
              │  Idempotency → Rule Evaluator → Condition       │
              │  Evaluator → Schedule Checker → Rate Limiter    │
              │  → Template Renderer → Dispatcher Registry      │
              │       ↓          ↓         ↓         ↓          │
              │   Email    Webhook    Slack    SMS/Teams/...    │
              │  (SMTP / SendGrid / SES)                        │
              └─────────────────┬──────────────────────────────┘
                                │
              ┌─────────────────▼──────────────────┐
              │         PostgreSQL 16                │
              │  notification_log (immutable audit)  │
              │  notification_rules (JSONB conds)    │
              │  channels, tenants, inbound_sources  │
              └─────────────────────────────────────┘
```

**Bounded contexts:**

- **Event Ingestion** — accepts, validates, normalizes, enriches, and publishes domain events
- **Notification Routing** — evaluates rules with recursive condition trees, renders templates
- **Channel Dispatch** — pluggable dispatchers, retry with backoff, DLQ
- **Tenant Management** — multi-tenant isolation, API keys, channel config encryption

Four modules in a Maven monorepo with a React dashboard:

- `notifyflow-common` — shared domain types, DTOs, security, condition tree model
- `notifyflow-api` — REST gateway, inbound webhook adapters, management CRUD
- `notifyflow-processor` — Kafka consumer, routing engine, all channel dispatchers
- `notifyflow-dashboard` — React 18 + TypeScript + Vite 5 SPA

---

## Quick Start

**Prerequisites:** Docker Desktop, Java 21, Maven 3.9+, Node.js 20+

```bash
# ── 1. Clone ──
git clone https://github.com/dahch/notifyflow.git && cd NotifyFlow

# ── 2. Start infrastructure ──
docker compose up -d
# Wait ~30s for all containers to become healthy
docker compose ps
# Expected: postgres(healthy), redis(healthy), kafka(healthy), kafka-ui(up), mailhog(up)

# ── 3. Build common module ──
mvn clean install -pl notifyflow-common -DskipTests

# ── 4. Run API (terminal 1) ──
mvn spring-boot:run -pl notifyflow-api

# ── 5. Run Processor (terminal 2) ──
mvn spring-boot:run -pl notifyflow-processor

# ── 6. Run Dashboard (terminal 3) ──
cd notifyflow-dashboard && npm install && npm run dev

# ── 7. Verify health ──
curl -s http://localhost:8080/actuator/health | python3 -m json.tool
curl -s http://localhost:8081/actuator/health | python3 -m json.tool
# Both should return {"status":"UP"}
```

### Seed Demo Data

```bash
docker exec notifyflow-postgres psql -U notifyflow -d notifyflow -c "
  INSERT INTO tenants(id,name,api_key)
  VALUES('11111111-1111-1111-1111-111111111111','acme','acme-api-key-dev-001');

  INSERT INTO channels(id,tenant_id,name,type,provider,config)
  VALUES('22222222-2222-2222-2222-222222222222','11111111-1111-1111-1111-111111111111','Dev SMTP','EMAIL','smtp',
    '{\"provider\":\"smtp\",\"host\":\"host.docker.internal\",\"port\":\"1025\",\"fromEmail\":\"no-reply@acme.com\",\"fromName\":\"NotifyFlow\"}'::jsonb);

  INSERT INTO notification_rules(id,tenant_id,name,event_type,channel_ids,template,priority)
  VALUES('33333333-3333-3333-3333-333333333333','11111111-1111-1111-1111-111111111111','Payment Alert','payment.failed',
    ARRAY['22222222-2222-2222-2222-222222222222']::uuid[],'Payment of {{payload.amount}} {{payload.currency}} failed for order {{payload.orderId}}',10);

  INSERT INTO notification_rules(id,tenant_id,name,event_type,conditions,channel_ids,template,priority)
  VALUES('44444444-4444-4444-4444-444444444444','11111111-1111-1111-1111-111111111111','High Value Alert','payment.failed',
    '{\"operator\":\"AND\",\"conditions\":[{\"field\":\"amount\",\"op\":\"GT\",\"value\":1000}]}'::jsonb,
    ARRAY['22222222-2222-2222-2222-222222222222']::uuid[],'HIGH VALUE: {{payload.amount}} {{payload.currency}}',20);

  INSERT INTO inbound_sources(id,tenant_id,platform,name,config)
  VALUES('55555555-5555-5555-5555-555555555555','11111111-1111-1111-1111-111111111111','stripe','Stripe Production',
    '{\"webhookSecret\":\"whsec_test_secret_key_12345\"}'::jsonb);
"
```

### Fire a Test Event

```bash
curl -s -X POST http://localhost:8080/api/v1/events \
  -H "Content-Type: application/json" \
  -H "X-Api-Key: acme-api-key-dev-001" \
  -d '{
    "eventType": "payment.failed",
    "eventId": "evt-test-001",
    "occurredAt": "2026-06-28T12:00:00Z",
    "payload": { "orderId": "ord-abc", "amount": 1500.00, "currency": "EUR" }
  }' | python3 -m json.tool
```

- **Response:** `{"eventId":"evt-test-001","status":"ACCEPTED","traceId":"..."}`
- **Email:** Open http://localhost:8025 → see the rendered template email
- **DB:** `docker exec notifyflow-postgres psql -U notifyflow -d notifyflow -c "SELECT status, attempt FROM notification_log WHERE event_id='evt-test-001';"`
- **Dashboard:** Open http://localhost:5173 → enter `acme-api-key-dev-001` as the API key
- **Kafka UI:** http://localhost:8082 → browse `domain.events` topic messages

---

## API Reference

All endpoints prefixed with `/api/v1`. Auth: `X-Api-Key` header (resolved to tenant via `TenantLookupService`). Inbound webhook endpoints additionally verify platform-specific signatures.

### Event Ingestion

```
POST /api/v1/events
Auth: X-Api-Key
```

Publish a domain event. Validated, enriched with traceId/tenantId/receivedAt, published to Kafka.

**Request:**

```json
{
  "eventType": "payment.failed",
  "eventId": "evt_abc123",
  "occurredAt": "2026-06-27T10:30:00Z",
  "payload": {
    "orderId": "ord_xyz",
    "userId": "usr_001",
    "amount": 1500.0,
    "currency": "EUR"
  }
}
```

**Response `202 Accepted`:**

```json
{
  "eventId": "evt_abc123",
  "status": "ACCEPTED",
  "traceId": "e4a7b3c2-..."
}
```

**Validations:**
| Rule | Detail |
|---|---|
| `eventType` pattern | `^[a-z][a-z0-9]*\.[a-z][a-z0-9._]*$` |
| `payload` size | max 64 KB (Jakarta Bean Validation) |
| `occurredAt` | within ±24h of server time (`Instant.now()`) |
| Missing auth | `401` — `{"eventId":"...","status":"UNAUTHORIZED"}` |
| Validation failure | `400` — `{"error":"Bad Request","message":"..."}` |

### Inbound Webhooks

```
POST /api/v1/inbound/{platform}
Auth: X-Api-Key + platform signature header
```

Receives third-party webhooks. The `{platform}` segment selects the adapter from `InboundAdapterRegistry`. Signature is verified before any processing.

**Platforms and their signature headers:**

| Platform | Signature Header                  | Verification               |
| -------- | --------------------------------- | -------------------------- |
| `stripe` | `Stripe-Signature: t=...,v1=...`  | HMAC-SHA256 with `whsec_*` |
| `github` | `X-Hub-Signature-256: sha256=...` | HMAC-SHA256                |

**Event type normalization (from raw to canonical):**

| Platform | Raw event type                    | Normalized `eventType`   |
| -------- | --------------------------------- | ------------------------ |
| Stripe   | `payment_intent.payment_failed`   | `payment.failed`         |
| Stripe   | `customer.subscription.deleted`   | `subscription.cancelled` |
| GitHub   | `push` (ref: `refs/heads/main`)   | `github.push`            |
| GitHub   | `pull_request` (action: `opened`) | `github.pr.opened`       |

**Stripe webhook example:**

```bash
TIMESTAMP=$(date +%s)
PAYLOAD='{"id":"evt_stripe_test","type":"payment_intent.payment_failed",...}'
SIGNED=$(echo -n "$TIMESTAMP.$PAYLOAD" | openssl dgst -sha256 -hmac "whsec_test_secret_key_12345" | awk '{print $NF}')

curl -s -X POST http://localhost:8080/api/v1/inbound/stripe \
  -H "Content-Type: application/json" \
  -H "X-Api-Key: acme-api-key-dev-001" \
  -H "Stripe-Signature: t=$TIMESTAMP,v1=$SIGNED" \
  -d "$PAYLOAD"
```

**Response `200 OK`:** `{"status":"ACCEPTED","eventId":"evt_stripe_test"}`

> Webhook adapters return `200` immediately (Stripe requires fast ACK). Processing is async via Kafka.

### Rules CRUD

```
GET    /api/v1/rules              — List all rules for tenant
POST   /api/v1/rules              — Create rule
PATCH  /api/v1/rules/{id}/toggle  — Toggle active/inactive
DELETE /api/v1/rules/{id}         — Delete rule
```

**POST /api/v1/rules — request:**

```json
{
  "name": "Notify failed payment",
  "eventType": "payment.failed",
  "channelIds": ["22222222-2222-2222-2222-222222222222"],
  "template": "Payment of {{payload.amount}} {{payload.currency}} failed",
  "priority": 10,
  "conditions": {
    "operator": "AND",
    "conditions": [{ "field": "amount", "op": "GT", "value": 1000 }]
  }
}
```

**Response `200`:**

```json
{
  "id": "abcdef12-...",
  "name": "Notify failed payment",
  "active": true
}
```

Fields: `name` (string), `eventType` (string), `priority` (int, higher = evaluated first), `channelIds` (UUID[]), `template` (string with `{{payload.field}}` interpolation), `conditions` (JSONB — `null` means "always matches").

**PATCH /api/v1/rules/{id}/toggle:**

```json
{ "id": "abc...", "toggled": true }
```

**DELETE /api/v1/rules/{id}:**

```json
{ "id": "abc...", "deleted": true }
```

### Channels CRUD

```
GET     /api/v1/channels          — List channels for tenant
POST    /api/v1/channels          — Create channel
DELETE  /api/v1/channels/{id}     — Delete channel
POST    /api/v1/channels/{id}/test — Send test message
```

**POST /api/v1/channels — request (SMTP):**

```json
{
  "name": "Transactional SMTP",
  "type": "EMAIL",
  "provider": "smtp",
  "config": {
    "host": "smtp.example.com",
    "port": "587",
    "fromEmail": "no-reply@acme.com",
    "fromName": "Acme"
  }
}
```

**Channel types:** `EMAIL`, `WEBHOOK`, `SLACK`, `TEAMS`, `DISCORD`, `SMS`

**Email providers (configured via `provider` field in config):**
| Provider | Config fields | When to use |
|---|---|---|
| `smtp` | `host`, `port`, `username`, `password`, `tls` | Generic / dev (MailHog) |
| `sendgrid` | `apiKey`, `fromEmail`, `fromName` | Production |
| `ses` | `region`, `fromEmail` (IAM role) | AWS-native |
| `mailgun` | `apiKey`, `domain` | EU data residency |

**POST /api/v1/channels/{id}/test:**

```json
{ "success": true, "message": "Channel test successful (no-op)" }
```

> Currently a no-op placeholder. Real SMTP/SendGrid probe pending Phase 4.

### Inbound Sources CRUD

```
GET     /api/v1/inbound-sources              — List sources for tenant
POST    /api/v1/inbound-sources              — Create source
DELETE  /api/v1/inbound-sources/{id}         — Delete source
POST    /api/v1/inbound-sources/{id}/rotate-secret — Rotate signing secret
```

**POST /api/v1/inbound-sources — request (GitHub):**

```json
{
  "name": "GitHub Org",
  "platform": "github",
  "config": { "webhookSecret": "ghwebhook_xxx" }
}
```

**POST /api/v1/inbound-sources/{id}/rotate-secret — response:**

```json
{ "newSecret": "whsec_a1b2c3d4e5f6g7h8i9j0k1l2" }
```

### Notifications Log

```
GET  /api/v1/notifications                — Paginated notification log
POST /api/v1/notifications/{id}/replay    — Replay FAILED/DLQ notification
```

**Query parameters:**
| Param | Type | Description |
|---|---|---|
| `page` | int (default 0) | Zero-indexed page |
| `size` | int (default 20) | Items per page |
| `status` | string | Filter: `SENT`, `FAILED`, `DLQ`, `DUPLICATE`, `SCHEDULED`, `RETRYING` |
| `eventType` | string | Filter by event type |
| `sourcePlatform` | string | Filter: `stripe`, `github`, or null for direct API |

**Response `200`:**

```json
{
  "data": [
    {
      "id": "notif-001",
      "eventId": "evt_abc123",
      "eventType": "payment.failed",
      "sourcePlatform": "stripe",
      "channelId": "22222222-2222-2222-2222-222222222222",
      "status": "SENT",
      "attempt": 1,
      "errorMessage": null,
      "dispatchedAt": "2026-06-28T12:00:05Z",
      "createdAt": "2026-06-28T12:00:03Z",
      "payload": { "orderId": "ord-xyz", "amount": 1500.0, "currency": "EUR" }
    }
  ],
  "total": 42,
  "page": 0,
  "size": 20
}
```

**POST /api/v1/notifications/{id}/replay:**

```json
{ "id": "notif-001", "status": "REPLAYED" }
```

> `NotificationReplayService` validates the notification exists and is in `FAILED` or `DLQ` status. Replayed notifications re-enter the dispatch pipeline.

### Metrics

```
GET /api/v1/metrics
Auth: X-Api-Key
```

Dashboard metrics computed via `JdbcTemplate` queries against `notification_log` and `notification_rules`.

**Response `200`:**

```json
{
  "eventsToday": 5,
  "eventsYesterday": 0,
  "deliveryRate": 100.0,
  "activeRules": 3,
  "dlqItems": 0,
  "timeline": [
    { "time": "06:00", "count": 0 },
    { "time": "12:00", "count": 5 },
    { "time": "18:00", "count": 0 }
  ],
  "topEventTypes": [{ "eventType": "payment.failed", "count": 5 }],
  "bySource": [{ "source": "direct", "count": 5 }],
  "byChannel": [{ "channelType": "EMAIL", "sent": 5, "failed": 0 }]
}
```

### Health & Observability

```
GET /actuator/health           — Spring Boot health endpoint
GET /actuator/prometheus       — Prometheus scrape endpoint
```

**`/actuator/health` — API (8080):**

```json
{
  "status": "UP",
  "components": {
    "db": { "status": "UP" },
    "redis": { "status": "UP", "details": { "ping": "PONG" } }
  }
}
```

**`/actuator/health` — Processor (8081):**

```json
{
  "status": "UP",
  "components": {
    "db": { "status": "UP" },
    "redis": { "status": "UP", "details": { "ping": "PONG" } },
    "kafka": {
      "status": "UP",
      "details": { "bootstrapServers": "localhost:9092" }
    }
  }
}
```

> `HealthIndicators.java` registers custom indicators: `kafkaHealthIndicator` (validates cluster connectivity via `AdminClient.describeCluster`) and `redisHealthIndicator` (validates via `ConnectionFactory.ping`).

**`/actuator/prometheus` — Sample output:**

```
# HELP notifyflow_events_received_total Total domain events received
# TYPE notifyflow_events_received_total counter
notifyflow_events_received_total 5.0

# HELP notifyflow_notifications_dispatched_total Total notifications dispatched
# TYPE notifyflow_notifications_dispatched_total counter
notifyflow_notifications_dispatched_total{tenant="acme",channelType="EMAIL",provider="smtp",status="SENT"} 10.0
notifyflow_notifications_dispatched_total{tenant="acme",channelType="EMAIL",provider="smtp",status="DLQ"} 0.0

# HELP notifyflow_notifications_dlq_total Total events published to DLQ
# TYPE notifyflow_notifications_dlq_total counter
notifyflow_notifications_dlq_total{tenant="acme"} 0.0

# HELP notifyflow_notifications_duplicate_total Total duplicate events detected
# TYPE notifyflow_notifications_duplicate_total counter
notifyflow_notifications_duplicate_total{tenant="acme"} 2.0

# HELP notifyflow_dispatch_duration_seconds Dispatch duration in seconds
# TYPE notifyflow_dispatch_duration_seconds summary
notifyflow_dispatch_duration_seconds_count{channelType="EMAIL",provider="smtp"} 10.0

# HELP notifyflow_routing_evaluation_duration_seconds Rule evaluation duration
# TYPE notifyflow_routing_evaluation_duration_seconds summary
notifyflow_routing_evaluation_duration_seconds_count 5.0

# HELP notifyflow_events_inbound_adapter_total Inbound adapter events
# TYPE notifyflow_events_inbound_adapter_total counter
notifyflow_events_inbound_adapter_total{tenant="acme",platform="stripe",status="ACCEPTED"} 1.0

# HELP notifyflow_rules_active_count Active rules gauge
# TYPE notifyflow_rules_active_count gauge
notifyflow_rules_active_count{tenant="acme"} 3.0
```

---

## Condition System

Conditions are stored as JSONB in `notification_rules.conditions` and evaluated recursively by `RecursiveConditionEvaluator`. A null conditions field means "always matches."

### Structure

A condition tree is a recursive `ConditionNode` (record) with two modes:

**Leaf node** — evaluates a single predicate against a payload field:

```json
{ "field": "amount", "op": "GT", "value": 1000 }
```

**Composite node** — combines children with a logical operator:

```json
{
  "operator": "AND",
  "conditions": [
    { "field": "amount", "op": "GT", "value": 1000 },
    { "field": "currency", "op": "EQ", "value": "EUR" }
  ]
}
```

**Negation uses a NOT wrapper:**

```json
{
  "operator": "NOT",
  "conditions": [{ "field": "status", "op": "EQ", "value": "refunded" }]
}
```

### 11 Leaf Operators

| Operator      | Description                                     | Example                     |
| ------------- | ----------------------------------------------- | --------------------------- |
| `EQ`          | Equals (numeric-aware: `BigDecimal` comparison) | `amount EQ 1500`            |
| `NEQ`         | Not equals                                      | `currency NEQ "USD"`        |
| `GT`          | Greater than (numeric)                          | `amount GT 1000`            |
| `GTE`         | Greater than or equal (numeric)                 | `amount GTE 500`            |
| `LT`          | Less than (numeric)                             | `attempts LT 3`             |
| `LTE`         | Less than or equal (numeric)                    | `priority LTE 5`            |
| `IN`          | Value present in list                           | `currency IN ["EUR","GBP"]` |
| `NOT_IN`      | Value absent from list                          | `currency NOT_IN ["USD"]`   |
| `CONTAINS`    | String contains (toString)                      | `ref CONTAINS "main"`       |
| `IS_NULL`     | Field missing or null                           | `error IS_NULL`             |
| `IS_NOT_NULL` | Field present and non-null                      | `error IS_NOT_NULL`         |

### 3 Composite Operators

| Operator | Behavior                                                                   | Children required |
| -------- | -------------------------------------------------------------------------- | ----------------- |
| `AND`    | All children must evaluate to `true` (vacuous truth: no children → `true`) | 0+                |
| `OR`     | At least one child must evaluate to `true` (no children → `false`)         | 1+                |
| `NOT`    | Inverts the single child's result                                          | exactly 1         |

### Field Path Resolution

Leaf `field` values can use dot notation: `payload.order.amount`. Paths with a `payload.` prefix are automatically stripped before traversal.

### Complex Example

```json
{
  "operator": "AND",
  "conditions": [
    { "field": "amount", "op": "GT", "value": 1000 },
    {
      "operator": "OR",
      "conditions": [
        { "field": "currency", "op": "IN", "value": ["EUR", "GBP"] },
        { "field": "plan", "op": "EQ", "value": "premium" }
      ]
    },
    {
      "operator": "NOT",
      "conditions": [{ "field": "refunded", "op": "EQ", "value": true }]
    }
  ]
}
```

**Evaluation:** `(amount > 1000) AND (currency IN [EUR,GBP] OR plan = "premium") AND (NOT refunded = true)`

### Implementation

```java
// RecursiveConditionEvaluator.java
public boolean evaluate(ConditionNode node, Map<String,Object> payload) {
    if (node == null) return true;
    if (node.isLeaf()) return evaluateLeaf(node, payload);
    return switch (node.operator()) {
        case AND -> children.stream().allMatch(c -> evaluate(c, payload));
        case OR  -> children.stream().anyMatch(c -> evaluate(c, payload));
        case NOT -> !evaluate(children.get(0), payload);
        default  -> false;
    };
}
```

---

## Resilience

### Idempotency

Duplicate events (same `(tenantId, eventId)`) are detected before any routing logic runs.

- **Primary:** Redis with 24h TTL (`SET key "1" EX 86400`). O(1) lookup.
- **Fallback:** PostgreSQL `SELECT EXISTS(...)` on `notification_log` if Redis is unavailable.
- **Behavior:** Duplicate returns `DUPLICATE` status, logged to `notification_log`, no dispatch.

### Retry

| Parameter       | Value                                                               |
| --------------- | ------------------------------------------------------------------- |
| Max attempts    | 3                                                                   |
| Backoff         | Exponential: 2s × 2.0×                                              |
| Max backoff     | 30s                                                                 |
| Retry on        | `DispatchTransientException` (SMTP timeout, 5xx, connection errors) |
| Do NOT retry on | `DispatchPermanentException` (invalid config, 4xx, bad API key)     |

Implementation: Spring Retry `RetryTemplate` (programmatic, per-dispatch), configured in `RetryConfig.java`.

### Dead Letter Queue

After 3 failed retry attempts:

1. Full error context (exception class, message, attempt count, timestamp) is wrapped in a `DomainEventEnvelope`
2. Published to Kafka `notify.dlq` topic (keyed by `tenantId`)
3. `notification_log` updated: `status=DLQ`, `attempt=3`
4. Prometheus counter `notifyflow_notifications_dlq_total` incremented

### Replay

_Manual:_ `POST /api/v1/notifications/{id}/replay` — re-enters the dispatch pipeline for `FAILED` or `DLQ` notifications.

_Via Dashboard:_ Logs page → expand row → "Replay" button.

### TraceId Propagation

```
API (X-Trace-Id header or generated UUID)
  → MDC.put("traceId",...)
  → Kafka ProducerRecord header "traceId"
    → DomainEventConsumer reads header
      → MDC.put("traceId",...)
        → All processor logs, DLQ events, notification_log entries carry the same traceId
```

End-to-end: a single `traceId` flows from inbound HTTP request through Kafka to every dispatched notification log entry.

---

## Security

### API Key Authentication

- Read from `X-Api-Key` header in `TenantContextFilter` (a `OncePerRequestFilter`)
- Resolved to tenant UUID via `TenantLookupService`
- Injected as `MDC.put("tenantId",...)` before any handler runs
- Missing/invalid → `401 UNAUTHORIZED`

### Inbound Webhook Signature Verification

Each platform adapter verifies the signature before processing. Uses **constant-time comparison** (`MessageDigest.isEqual`) to prevent timing attacks.

```java
// StripeInboundAdapter — HMAC-SHA256
boolean verifySignature(String rawBody, String signatureHeader, String secret) {
    String expectedSig = HmacUtils.hmacSha256Hex(secret, rawBody);
    return MessageDigest.isEqual(
        expectedSig.getBytes(StandardCharsets.UTF_8),
        extractSignatureFromHeader(signatureHeader).getBytes(StandardCharsets.UTF_8)
    );
}
```

Invalid signature → `401` — "Invalid signature" — returned **before** any business logic runs.

### Outbound Webhook Signing

`WebhookDispatcher` signs outbound requests with HMAC-SHA256 and includes the signature in a configurable header (e.g., `X-NotifyFlow-Signature`). Receivers can verify payloads originated from NotifyFlow.

### Channel Config Encryption

`ConfigEncryptionService` encrypts sensitive channel config values (API keys, SMTP passwords, webhook secrets) before persisting to PostgreSQL `config` JSONB columns.

- **Algorithm:** AES-256-GCM (`AES/GCM/NoPadding`)
- **IV:** 12 random bytes per encryption, prepended to ciphertext
- **Tag:** 128-bit GCM authentication tag
- **Key:** 32-byte (256-bit) Base64-encoded, provided at construction

```java
ConfigEncryptionService encryption = new ConfigEncryptionService(base64Key);
String encrypted = encryption.encrypt("SG.my-sendgrid-key");   // → Base64
String decrypted = encryption.decrypt(encrypted);              // → plaintext
String masked    = encryption.mask("SG.my-sendgrid-key");      // → "SG****ey"
```

### PII Masking

`ConfigEncryptionService.mask()` — keeps first 2 and last 2 chars, replaces middle with `****`. Used in logs and API responses for API keys, SMTP passwords, webhook secrets.

---

## Prometheus Metrics

All metrics exposed at `/actuator/prometheus` on both API (8080) and Processor (8081). Registered via `MetricsService` using Micrometer `MeterRegistry`.

### Counters

| Metric                                      | Tags                                          | Description                          |
| ------------------------------------------- | --------------------------------------------- | ------------------------------------ |
| `notifyflow_events_received_total`          | —                                             | Events published to Kafka by the API |
| `notifyflow_notifications_dispatched_total` | `tenant`, `channelType`, `provider`, `status` | Notifications dispatched by channel  |
| `notifyflow_notifications_dlq_total`        | `tenant`                                      | Events published to DLQ              |
| `notifyflow_notifications_duplicate_total`  | `tenant`                                      | Duplicate events detected            |
| `notifyflow_events_inbound_adapter_total`   | `tenant`, `platform`, `status`                | Inbound webhook events by platform   |

### Timers (Summary)

| Metric                                           | Tags                      | Description                     |
| ------------------------------------------------ | ------------------------- | ------------------------------- |
| `notifyflow_dispatch_duration_seconds`           | `channelType`, `provider` | Dispatch time in seconds        |
| `notifyflow_routing_evaluation_duration_seconds` | —                         | Rule evaluation time in seconds |

### Gauges

| Metric                                       | Tags     | Description                     |
| -------------------------------------------- | -------- | ------------------------------- |
| `notifyflow_rules_active_count`              | `tenant` | Active rules per tenant         |
| `notifyflow_notifications_scheduled_pending` | `tenant` | Pending scheduled notifications |

---

## Project Structure

```
NotifyFlow/
├── pom.xml                                     # Root POM — multi-module, Spring Boot 3.3.6 parent
│
├── notifyflow-common/                          # Shared domain types, DTOs, security
│   └── src/main/java/com/notifyflow/common/
│       ├── domain/
│       │   ├── DomainEventEnvelope.java        # Record — canonical event across Kafka
│       │   ├── TenantId.java                   # Record — value object wrapping UUID
│       │   ├── NotificationStatus.java         # Enum — PENDING/SENT/FAILED/RETRYING/SCHEDULED/DUPLICATE/DLQ
│       │   ├── Operator.java                   # Enum — EQ/NEQ/GT/GTE/LT/LTE/IN/NOT_IN/CONTAINS/IS_NULL/IS_NOT_NULL
│       │   ├── ChannelType.java                # Enum — EMAIL/WEBHOOK/SLACK/TEAMS/DISCORD/SMS
│       │   ├── DispatchResult.java             # Record — success, status, messageId, errorMessage, durationMs
│       │   ├── RenderedNotification.java       # Record — recipient, subject, body, channelType, config
│       │   └── condition/
│       │       ├── ConditionNode.java          # Record — recursive tree with AND/OR/NOT/leaf
│       │       └── NodeType.java               # Enum — AND, OR, NOT, LEAF
│       ├── dto/
│       │   ├── EventMessageDto.java            # Record — validated request body
│       │   └── EventResponseDto.java           # Record — eventId, status, traceId
│       └── security/
│           ├── ConfigEncryptionService.java    # AES-256-GCM encrypt/decrypt/mask
│           └── EncryptionException.java
│
├── notifyflow-api/                             # REST gateway — event ingestion + management CRUD
│   ├── Dockerfile                              # eclipse-temurin:21-jre-alpine
│   └── src/main/
│       ├── resources/
│       │   ├── application.yml                 # Port 8080, DB/Redis/Kafka, Flyway, Actuator
│       │   ├── logback-spring.xml              # Structured JSON logging with MDC traceId
│       │   └── db/migration/
│       │       └── V1__initial_schema.sql      # tenants, inbound_sources, channels, notification_rules, notification_log
│       └── java/com/notifyflow/api/
│           ├── NotifyFlowApiApplication.java
│           ├── config/
│           │   ├── TenantContextFilter.java    # OncePerRequestFilter — X-Api-Key → MDC tenantId
│           │   └── TenantLookupService.java    # Resolves API key → tenant UUID
│           ├── application/
│           │   ├── EventIngestionService.java  # Validates, enriches, publishes to Kafka
│           │   ├── NotificationReplayService.java
│           │   ├── NotificationNotFoundOrNotReplayableException.java
│           │   └── ReplayFailedException.java
│           ├── web/
│           │   ├── EventController.java        # POST /api/v1/events
│           │   ├── InboundWebhookController.java # POST /api/v1/inbound/{platform}
│           │   ├── ManagementController.java   # Metrics, Rules, Channels, InboundSources, Notifications CRUD
│           │   └── NotificationController.java # POST /api/v1/notifications/{id}/replay
│           ├── infrastructure/
│           │   ├── inbound/
│           │   │   ├── InboundWebhookAdapter.java      # Interface — platform(), verifySignature(), normalize()
│           │   │   ├── InboundAdapterRegistry.java     # Maps platform → adapter
│           │   │   ├── StripeInboundAdapter.java       # HMAC-SHA256, payment_intent.* → payment.*
│           │   │   ├── GithubInboundAdapter.java       # X-Hub-Signature-256, push/PR mapping
│           │   │   ├── InvalidSignatureException.java
│           │   │   ├── NormalizationException.java
│           │   │   └── UnsupportedPlatformException.java
│           │   └── persistence/
│           │       ├── ChannelEntity.java / ChannelRepository.java
│           │       ├── NotificationRuleEntity.java / NotificationRuleRepository.java
│           │       ├── InboundSourceEntity.java / InboundSourceRepository.java
│           │       └── NotificationLogEntity.java / NotificationLogRepository.java
│
├── notifyflow-processor/                       # Kafka consumer — routing engine + all dispatchers
│   ├── Dockerfile                              # eclipse-temurin:21-jre-alpine
│   └── src/main/
│       ├── resources/
│       │   ├── application.yml                 # Port 8081, Kafka consumer, Redis, SMTP mail config
│       │   └── logback-spring.xml
│       └── java/com/notifyflow/processor/
│           ├── NotifyFlowProcessorApplication.java
│           ├── config/
│           │   ├── RetryConfig.java            # RetryTemplate: 3 attempts, 2s×2.0, max 30s
│           │   ├── RuleCacheConfig.java        # Caffeine cache: 30s TTL, max 1000 entries
│           │   ├── HealthIndicators.java       # Kafka + Redis health indicators
│           │   ├── MetricsConfig.java
│           │   ├── WebClientConfig.java
│           │   ├── KafkaConsumerConfig.java
│           │   ├── KafkaProducerConfig.java    # For DLQ publisher
│           │   └── DevConfiguration.java
│           ├── domain/
│           │   ├── routing/
│           │   │   ├── Rule.java               # Domain — id, name, eventType, conditions, channelIds, template, priority
│           │   │   ├── RuleRepository.java     # Interface — findActiveByTenantAndEventType
│           │   │   ├── RuleEvaluator.java      # Loads cached rules, evaluates conditions, renders templates
│           │   │   ├── RuleEvaluationResult.java # Record — matched rule + rendered message + target channel IDs
│           │   │   ├── ConditionEvaluator.java # Interface — evaluate(ConditionNode, payload)
│           │   │   └── RecursiveConditionEvaluator.java # AND/OR/NOT + 11 leaf operators
│           │   └── dispatch/
│           │       ├── EmailMessage.java
│           │       └── EmailResult.java
│           ├── application/
│           │   ├── EventProcessorService.java  # Core pipeline — idempotency → rules → schedule → dispatch → DLQ
│           │   ├── IdempotencyService.java     # Redis (24h TTL) + PostgreSQL fallback
│           │   ├── MetricsService.java         # Micrometer counters, timers, gauges
│           │   └── ScheduleCheckerService.java
│           ├── infrastructure/
│           │   ├── kafka/
│           │   │   ├── DomainEventConsumer.java    # @KafkaListener on domain.events
│           │   │   ├── ScheduledEventConsumer.java
│           │   │   └── DlqPublisher.java           # Publishes to notify.dlq with error context
│           │   ├── dispatch/
│           │   │   ├── ChannelDispatcher.java      # Interface — supports(), dispatch()
│           │   │   ├── DispatcherRegistry.java     # Maps ChannelType → ChannelDispatcher
│           │   │   ├── EmailDispatcher.java        # Delegates to EmailProviderRegistry
│           │   │   ├── WebhookDispatcher.java      # POST to URL with HMAC signing
│           │   │   ├── SlackDispatcher.java        # Block Kit API / Incoming Webhook
│           │   │   ├── TeamsDispatcher.java        # Adaptive Card via webhook
│           │   │   ├── DiscordDispatcher.java      # Embed via webhook
│           │   │   ├── SmsDispatcher.java          # Twilio
│           │   │   ├── DispatchTransientException.java
│           │   │   ├── DispatchPermanentException.java
│           │   │   ├── UnsupportedChannelException.java
│           │   │   └── email/
│           │   │       ├── EmailProvider.java      # Interface — name(), send()
│           │   │       ├── EmailProviderRegistry.java
│           │   │       ├── SmtpEmailProvider.java  # JavaMailSender
│           │   │       ├── SendGridEmailProvider.java
│           │   │       ├── SesEmailProvider.java
│           │   │       └── UnsupportedEmailProviderException.java
│           │   └── persistence/
│           │       ├── NotificationLogEntity.java / NotificationLogRepository.java
│           │       ├── NotificationRuleEntity.java / NotificationRuleRepository.java
│           │       └── JpaRuleRepository.java      # JPA adapter for RuleRepository interface
│
├── notifyflow-dashboard/                        # React 18 SPA — Vite 5, TailwindCSS, Zustand, TanStack Query
│   ├── package.json
│   ├── vite.config.ts                          # Proxy /api → localhost:8080, path aliases
│   ├── tailwind.config.js                      # Dark mode, brand colors, indigo glow shadows
│   └── src/
│       ├── app/
│       │   ├── App.tsx                          # QueryClientProvider + RouterProvider + dark mode
│       │   ├── main.tsx
│       │   └── providers/Router.tsx             # React Router 6 — 5 pages
│       ├── pages/
│       │   ├── DashboardPage/                   # Metrics cards, timeline chart, event type pie
│       │   ├── RulesPage/                       # Rule list, create/edit form, ConditionBuilder
│       │   │   └── ConditionBuilder.tsx          # AND/OR groups, operator selects, field/value inputs
│       │   ├── ChannelsPage/                    # Channel CRUD with per-type dynamic forms
│       │   ├── InboundSourcesPage/              # Adapter management, webhook URL copy, secret rotation
│       │   └── LogsPage/                        # Filtered notification table, expandable JSON, replay button
│       ├── features/
│       │   ├── metrics/useMetrics.ts            # TanStack Query hook for /metrics
│       │   ├── rules/useRules.ts
│       │   ├── channels/useChannels.ts
│       │   ├── inboundSources/useInboundSources.ts
│       │   └── logs/useLogs.ts
│       ├── entities/
│       │   ├── rule/types.ts
│       │   ├── channel/types.ts
│       │   ├── inboundSource/types.ts
│       │   ├── notification/types.ts
│       │   └── metrics/types.ts
│       └── shared/
│           ├── api/client.ts                    # Axios instance, API key interceptor, error handler
│           ├── store/authStore.ts               # Zustand store — apiKey + localStorage persistence
│           ├── ui/
│           │   ├── Layout.tsx                   # Sidebar + dark mode toggle
│           │   ├── StatusBadge.tsx              # SENT=green, FAILED=red, DLQ=orange, etc.
│           │   ├── JsonViewer.tsx               # Expandable JSON payload display
│           │   ├── Pagination.tsx
│           │   └── ConfirmDialog.tsx
│           └── lib/utils.ts
│
├── docker-compose.yml                           # postgres:16-alpine, redis:7-alpine, kafka (KRaft), kafka-ui, mailhog
├── infra/
│   └── grafana/dashboards/notifyflow.json       # Grafana dashboard for processor metrics
└── .gitignore
```

---

## Environment Variables

### notifyflow-api (application.yml)

| Variable                         | Default                                       | Description         |
| -------------------------------- | --------------------------------------------- | ------------------- |
| `server.port`                    | `8080`                                        | API HTTP port       |
| `spring.datasource.url`          | `jdbc:postgresql://localhost:5432/notifyflow` | PostgreSQL JDBC URL |
| `spring.datasource.username`     | `notifyflow`                                  | DB user             |
| `spring.datasource.password`     | `notifyflow_dev`                              | DB password         |
| `spring.kafka.bootstrap-servers` | `localhost:9092`                              | Kafka bootstrap     |
| `spring.data.redis.host`         | `localhost`                                   | Redis host          |
| `spring.data.redis.port`         | `6379`                                        | Redis port          |

### notifyflow-processor (application.yml)

| Variable                                           | Default                                       | Description                   |
| -------------------------------------------------- | --------------------------------------------- | ----------------------------- |
| `server.port`                                      | `8081`                                        | Processor HTTP port           |
| `spring.datasource.url`                            | `jdbc:postgresql://localhost:5432/notifyflow` | Same DB as API                |
| `spring.datasource.username`                       | `notifyflow`                                  |                               |
| `spring.datasource.password`                       | `notifyflow_dev`                              |                               |
| `spring.kafka.bootstrap-servers`                   | `localhost:9092`                              | Kafka bootstrap               |
| `spring.kafka.consumer.group-id`                   | `notifyflow-processor`                        | Consumer group                |
| `spring.kafka.listener.concurrency`                | `3`                                           | Concurrent consumers          |
| `spring.data.redis.host`                           | `localhost`                                   | Redis for idempotency         |
| `NOTIFYFLOW_SMTP_HOST`                             | `localhost`                                   | SMTP server host              |
| `NOTIFYFLOW_SMTP_PORT`                             | `1025`                                        | SMTP server port              |
| `spring.mail.protocol`                             | `smtp`                                        | Mail protocol                 |
| `spring.mail.properties.mail.smtp.auth`            | `false`                                       | SMTP auth (false for MailHog) |
| `spring.mail.properties.mail.smtp.starttls.enable` | `false`                                       | STARTTLS (false for MailHog)  |

### Dashboard (vite.config.ts)

| Variable        | Default                 | Description          |
| --------------- | ----------------------- | -------------------- |
| `VITE_DEV_PORT` | `5173`                  | Vite dev server port |
| Proxy `/api` →  | `http://localhost:8080` | API proxy in dev     |

### Docker Compose

| Service        | Port                                    | Credentials                     |
| -------------- | --------------------------------------- | ------------------------------- |
| PostgreSQL 16  | `5432`                                  | `notifyflow` / `notifyflow_dev` |
| Redis 7        | `6379`                                  | (none)                          |
| Kafka (KRaft)  | `9092` (PLAINTEXT), `9093` (controller) | (none)                          |
| Kafka UI       | `8082`                                  | (none)                          |
| MailHog SMTP   | `1025`                                  | (none)                          |
| MailHog Web UI | `8025`                                  | (none)                          |

---

## Testing

### Unit Tests

```bash
mvn test -pl notifyflow-common
mvn test -pl notifyflow-processor
```

Key test files:

| Test                                                                  | Covers                                            |
| --------------------------------------------------------------------- | ------------------------------------------------- |
| `RecursiveConditionEvaluatorTest`                                     | All 11 operators, AND/OR/NOT nesting, edge cases  |
| `RuleEvaluatorTest`                                                   | Rule matching, template rendering, cache behavior |
| `IdempotencyServiceTest`                                              | Redis hit/miss, PostgreSQL fallback               |
| `ScheduleCheckerServiceTest`                                          | Timezone, day, hour window logic                  |
| `DispatcherRegistryTest`                                              | Auto-discovery of ChannelDispatcher beans         |
| `SmtpEmailProviderTest`                                               | SMTP dispatch                                     |
| `WebhookDispatcherTest`                                               | Outbound webhook dispatch + HMAC signing          |
| `SlackDispatcherTest`, `DiscordDispatcherTest`, `TeamsDispatcherTest` | Platform-specific dispatch                        |
| `DlqPublisherTest`                                                    | DLQ event construction and Kafka publish          |
| `ConfigEncryptionServiceTest`                                         | AES-256-GCM encrypt/decrypt round-trip            |
| `StripeInboundAdapterTest`                                            | Signature verification + event normalization      |
| `GithubInboundAdapterTest`                                            | Signature verification + push/PR mapping          |

### End-to-End: Full pipeline test

Run the API as a standalone server and hit it with curl (see [Quick Start](#quick-start)). Complete test plan: `TEST_PLAN.md` — 29 checks across 7 phases.

```bash
# Send event, verify it lands in notification_log
curl -s -X POST http://localhost:8080/api/v1/events \
  -H "X-Api-Key: acme-api-key-dev-001" \
  -H "Content-Type: application/json" \
  -d '{"eventType":"payment.failed","eventId":"evt-e2e-001","occurredAt":"2026-06-28T12:00:00Z","payload":{"amount":500}}'

sleep 3
docker exec notifyflow-postgres psql -U notifyflow -d notifyflow \
  -c "SELECT status FROM notification_log WHERE event_id='evt-e2e-001';"
# Expected: SENT
```

---

## Deployment

### Production Considerations

The Dockerfiles use `eclipse-temurin:21-jre-alpine` and copy the fat JARs. In production, you would add:

- **encryption:** set `NOTIFYFLOW_ENCRYPTION_KEY` env var (32-byte Base64) for `ConfigEncryptionService`
- **SMTP:** configure `NOTIFYFLOW_SMTP_HOST`, `NOTIFYFLOW_SMTP_PORT`, and enable auth/TLS for real SMTP providers
- **Kafka:** set `spring.kafka.properties.security.protocol=SASL_SSL` for Confluent Cloud / MSK
- **Redis:** set `spring.data.redis.password` for managed Redis
- **Database:** set `spring.datasource.url`, `username`, `password` for managed PostgreSQL
- **Secrets:** never hardcode API keys, webhook secrets, or SMTP passwords — use Kubernetes Secrets or Vault

### Scaling

- **notifyflow-api:** stateless, scales horizontally behind a load balancer
- **notifyflow-processor:** scales by increasing `spring.kafka.listener.concurrency` (per-instance) or adding instances (automatically redistributing Kafka partitions)
- **Kafka:** increase partition count on `domain.events` to match processor instance count for parallel processing

---

## Architecture Decisions (ADRs)

### ADR-001: Apache Kafka over RabbitMQ

**Rationale:** Log retention (7 days → replayable events), pull-based consumption (processor controls pace), partition-key ordering (all tenant events ordered), consumer group scaling. **Trade-off:** Higher operational complexity, mitigated by KRaft mode (no Zookeeper).

### ADR-002: Two independent Spring Boot applications

**Rationale:** Independent scaling (processor instances ≠ API instances), fault isolation (API keeps accepting events if processor is down), independent deployment. Shared `notifyflow-common` module avoids DTO duplication.

### ADR-003: Registry pattern for all extension points

**Rationale:** `DispatcherRegistry`, `EmailProviderRegistry`, `InboundAdapterRegistry` all follow the same pattern — Spring auto-injects all `@Component` implementations of an interface. Adding a channel, email provider, or inbound adapter = one new class implementing one interface. Zero changes to existing code. Open/Closed Principle.

### ADR-004: JSONB condition trees, in-memory evaluation

**Rationale:** No DSL to maintain, configurable per tenant at runtime, recursive evaluator is simple (microseconds for typical trees), fully unit-testable. **Trade-off:** Conditions are not SQL-queryable (for filtering purposes only) — acceptable since rule matching is in-memory.

### ADR-005: Canonical DomainEvent from all inbound sources

**Rationale:** All sources (direct API, Stripe, GitHub) produce the same `DomainEventEnvelope` before Kafka. Routing engine and dispatch pipeline never know the origin. `source_platform` stored in the log for observability without leaking into the routing model.

---

## Tech Stack

| Layer              | Technology                                                                  |
| ------------------ | --------------------------------------------------------------------------- |
| **Language**       | Java 21 (Virtual Threads)                                                   |
| **Framework**      | Spring Boot 3.3.6                                                           |
| **Messaging**      | Apache Kafka 7.7.1 (KRaft mode) — Spring Kafka 3.3.1                        |
| **Database**       | PostgreSQL 16 (JSONB, arrays, pgvector-ready)                               |
| **Cache**          | Redis 7 (idempotency, rate limiting) + Caffeine 3.1.8 (rule cache, 30s TTL) |
| **Migrations**     | Flyway (via Spring Boot auto-config)                                        |
| **Retry**          | Spring Retry (programmatic `RetryTemplate`)                                 |
| **Metrics**        | Micrometer → Prometheus                                                     |
| **Tracing**        | OpenTelemetry 1.43.0 + Logback MDC structured logging                       |
| **HTTP Client**    | Spring WebClient (reactive, for webhook/API dispatchers)                    |
| **Validation**     | Jakarta Bean Validation 3.0                                                 |
| **Email**          | JavaMailSender (SMTP), SendGrid SDK, AWS SES SDK v2                         |
| **SMS**            | Twilio SDK 10.6.6                                                           |
| **Rate Limiting**  | Bucket4j 8.10.1                                                             |
| **JSON Path**      | Jayway JsonPath 2.9.0                                                       |
| **Testing**        | JUnit 5, Mockito, Testcontainers (real Kafka + PostgreSQL)                  |
| **Build**          | Maven 3.9+ (multi-module)                                                   |
| **Frontend**       | React 18, TypeScript 5.7, Vite 5.4                                          |
| **State**          | Zustand 5.0, TanStack Query 5.60                                            |
| **Routing**        | React Router 6.28                                                           |
| **Charts**         | Recharts 2.15                                                               |
| **Styling**        | Tailwind CSS 3.4, dark mode                                                 |
| **API Client**     | Axios 1.7.9                                                                 |
| **Icons**          | Lucide React 2.21                                                           |
| **Infrastructure** | Docker Compose (Kafka, Postgres, Redis, MailHog, Kafka UI)                  |

---

## License

Private — portfolio project.

---
