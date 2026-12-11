---
name: testing-qa
description: "Provides confidence through layered, repeatable tests: unit, integration, contract, end-to-end, and exploratory checks that fail for the right reasons. Use when writing tests, fixing flaky tests, designing a test strategy, adding regression tests for a bug, or judging whether coverage is meaningful."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Engineering Practice"
---

# Testing and QA

## Core moves
- Test **behavior through public interfaces**, not implementation details. One reason to fail per test; names that state the scenario and expectation.
- Cover: happy path, boundaries (empty, one, max, off-by-one), invalid input, error/timeouts, concurrency/ordering where relevant, and the bug that motivated the change.
- **See it fail first** (red), then pass (green): a test that has never failed proves nothing.
- Pyramid: many fast deterministic unit tests, fewer integration tests at real boundaries (DB, queue, HTTP), few end-to-end tests for critical journeys.
- Make tests hermetic: control time, randomness, network, filesystem; use fakes at system edges, real objects inside.
- Data-driven (table/parametrized) tests for rules with many cases; property-based tests for invariants.

## Gotchas
- Flaky tests: fixed `sleep`, shared state, test-order dependence, real clocks/networks. Wait on conditions with timeouts; isolate state; quarantine and fix, never ignore.
- Over-mocking makes tests pass while production breaks; mock boundaries you own, not the thing under test.
- Coverage % measures executed lines, not asserted behavior. Use mutation testing or review of assertions for critical logic.
- Snapshot tests need review discipline; huge snapshots hide regressions.

## Verify
Report commands run, pass/fail counts, what is untested, and any known-flaky areas.
