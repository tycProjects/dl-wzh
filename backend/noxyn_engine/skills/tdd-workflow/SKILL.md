---
name: tdd-workflow
description: "Runs gated test-driven development with recorded evidence: define the interface, write a failing test and show it fail for the right reason, implement the minimum, refactor, then run the wider suite and an independent review. Use when building a feature, fixing a bug, changing behavior, or when asked for TDD, red-green-refactor, tests first, or a regression test."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.2.0"
  tier: deep
  domain: "Engineering Practice"
---

# TDD Workflow

Evidence over assertion: the trail is the plan, the failing test, the passing test, the review, and the final gates.

## Steps
1. **Define the contract.** Write the signature/API and 3-6 acceptance cases in plain words, including boundaries and one failure case.
2. **RED.** Write the smallest test for one case. Run it. Confirm it fails **for the expected reason** (assertion on missing behavior, not a typo, import error, or fixture bug). Record the command and the failing output summary.
3. **GREEN.** Write the least code that passes. No extra features.
4. **REFACTOR.** Improve names and structure with the suite green after each small step.
5. Repeat for the next case. Keep each cycle small (minutes, not hours).
6. **Widen.** Run the full relevant suite, type check, and lint (see `verification-loop`).
7. **Review.** Have a fresh-context reviewer (or a separate pass) look for missed cases, over-mocking, and weakened tests.

## Bugs
Reproduce first: write the test that fails on the current code, show it failing, then fix, then show it passing. If you cannot reproduce, add logging and gather evidence instead of guessing (see `debugging`).

## Gotchas
- A test that passes immediately proves nothing; it is testing the wrong thing or the behavior already exists.
- Never edit a test to make it pass unless the requirement changed; say so explicitly if it did.
- Assert behavior through public interfaces, not private calls or implementation order.
- Over-mocking hides integration bugs; mock the boundary you do not own.
- Coverage thresholds (for example 80%) are a smell detector, not proof; read the assertions on critical logic.
- Do not batch ten cases into one giant step; failures become hard to localize.
- Exploratory spikes and visual polish may start without tests, but add tests for any logic before merging.

## Evidence format for the report
```
RED   : <command>  -> <N failed; reason>
GREEN : <command>  -> <N passed>
WIDER : <suite/type/lint commands> -> <results>
Untested: <list>
```
