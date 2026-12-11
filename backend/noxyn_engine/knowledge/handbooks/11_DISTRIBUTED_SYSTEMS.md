# Distributed Systems

## Expect partial failure

In a distributed system, a component may be slow, unreachable, restarted, duplicated, or partitioned while others continue. A timeout tells a caller it stopped waiting; it does not prove the remote operation did not happen.

## Delivery semantics

Many queues and webhooks provide at-least-once delivery. Consumers should be idempotent. Use event IDs, deduplication windows, transactional inbox/outbox patterns, and reconciliation. Ordering may be per key, partition, or absent; design accordingly.

## Consistency

Define the consistency users actually require. Strong consistency can simplify decisions but add latency and reduce availability under partitions. Eventual consistency requires clear conflict resolution and user-facing handling of stale state.

## Resilience patterns

Timeouts, bounded retries, jitter, circuit breakers, bulkheads, rate limits, load shedding, queues, and graceful degradation are useful only when designed as a coherent system. Retries without idempotency can create duplicates; queues without backpressure can exhaust storage.

## Operations

Track dependency health, queue age, replication lag, error budgets, and recovery objectives. Test failover and restore procedures. Maintain runbooks for known failure classes.
