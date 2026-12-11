# Troubleshooting Playbook

## Make the failure observable

Capture the exact error, expected behavior, actual behavior, environment, version, reproduction steps, and relevant timestamps. Remove secrets and personal data before sharing logs.

## Reduce the problem

Create the smallest reproducible case. Change one variable at a time. Compare a working environment and failing environment. Identify the last known good version and recent changes. Check whether the failure is deterministic, intermittent, load-dependent, or user-specific.

## Follow the evidence

Trace the execution path and state transitions. Check inputs, configuration, permissions, dependency responses, and persistence. Use logs, metrics, traces, debuggers, profilers, and query plans as appropriate. Do not infer root cause from a single symptom.

## Fix and prevent recurrence

Correct the cause rather than suppressing the symptom. Add a regression test or monitoring signal. Document the workaround separately from the permanent fix. Verify adjacent paths and rollback behavior.

## Escalation

When blocked, report what was tried, exact results, missing access, and the smallest next diagnostic step. Never fabricate logs, command output, or test success.
