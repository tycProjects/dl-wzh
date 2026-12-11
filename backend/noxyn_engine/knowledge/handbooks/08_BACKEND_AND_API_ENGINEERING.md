# Backend and API Engineering

## Request lifecycle

A reliable request path has explicit parsing, validation, authentication, authorization, domain execution, persistence, and response mapping. Keep transport-specific concerns out of domain logic. Establish request deadlines and propagate cancellation.

## Contracts

Document path, method, parameters, request schema, response schema, errors, authentication, permissions, pagination, rate limits, and idempotency. Make compatibility expectations explicit. Add contract tests for important integrations.

## Resilience

Use bounded queues and concurrency. Set connection and request timeouts. Retry only transient operations and only when safe. Add jitter and an overall retry budget. Avoid cascading failures with bulkheads, circuit breakers, or load shedding where appropriate.

## Background work

Use durable queues for work that must survive process restart. Define at-least-once behavior, deduplication keys, poison message handling, visibility timeout, retry limit, and dead-letter review. Do not assume exactly-once execution across a network.

## Observability

Emit structured logs with request/trace IDs and safe fields. Measure latency distributions, error rates, saturation, queue age, dependency health, and business outcomes. Avoid secrets and personal data in logs.

## Operations

Use health checks with clear readiness/liveness meaning, graceful shutdown, resource limits, safe migrations, and deployment rollback. Rehearse backup restoration and dependency failure behavior.
