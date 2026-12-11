# Databases and Data Engineering

## Data modeling

Model stable entities, identifiers, relationships, lifecycle, and ownership. Use constraints to make invalid states harder to store. Normalize to reduce update anomalies; selectively denormalize for measured access patterns. Document units, null semantics, time zones, and money representation.

## Transactions

A transaction groups operations under database guarantees. Isolation levels trade concurrency for anomalies that applications must understand. Keep transactions short, define lock ordering, and handle deadlocks or serialization failures with bounded retries where safe.

## Query quality

Use parameterized queries. Select only needed columns. Inspect query plans on representative data. Add indexes for real filters, joins, and ordering; every index has storage and write costs. Watch for N+1 access, unbounded scans, expensive sorts, and high-cardinality joins.

## Migrations

Prefer expand-migrate-contract: add compatible schema, deploy code that can read old and new representations, backfill in controlled batches, verify, switch writes/reads, and remove obsolete schema later. Make migrations observable and resumable. Back up and rehearse restoration before destructive changes.

## Distributed data

Choose partition keys that distribute workload. Define consistency expectations and conflict resolution. Consumers should tolerate duplicate delivery and replay. Use schema versioning and data quality checks. Track freshness, volume, null rates, uniqueness, and lineage.

## Data safety

Classify personal and sensitive fields. Minimize collection. Restrict access. Encrypt in transit and at rest using supported platform controls. Define retention and deletion behavior. Keep secrets and sensitive records out of logs and analytics unless a justified, protected design requires them.
