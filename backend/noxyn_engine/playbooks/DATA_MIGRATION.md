# Safe Data Migration

1. Inventory schemas, consumers, data volume, and retention rules.
2. Back up and rehearse restore.
3. Design an expand-migrate-contract transition.
4. Make migration and backfill idempotent and resumable.
5. Validate counts, checksums, nulls, constraints, and business invariants.
6. Observe progress, locks, lag, and error rates.
7. Switch reads/writes only after verification.
8. Keep rollback/compatibility path until safe.
9. Remove obsolete schema in a later controlled release.
