# Testing and Quality Engineering

## Testing layers

- Unit tests check small deterministic behavior.
- Integration tests verify boundaries such as database, filesystem, queues, and external APIs.
- Contract tests verify assumptions between independently developed components.
- End-to-end tests validate critical user journeys.
- Property-based tests validate broad invariants over generated inputs.
- Fuzz tests explore malformed and adversarial input.
- Performance tests verify latency, throughput, memory, and capacity under representative load.

## Test design

Test behavior, not private implementation details. Include normal, boundary, invalid, permission-denied, timeout, duplicate, and recovery cases. Make tests deterministic with controlled clocks, IDs, fixtures, and external dependencies. Avoid sleep-based synchronization when events or condition polling can be used.

## Test value

Coverage is a map, not proof. A useful test detects a meaningful regression and explains the expected behavior. Remove flaky tests by identifying uncontrolled time, ordering, network, random, or shared-state assumptions.

## Release quality

Define required checks before coding. Run focused tests during work, then the broader suite. Review failures rather than skipping them to make a pipeline green. Store artifacts and test reports for traceability. State precisely which checks were not run and why.
