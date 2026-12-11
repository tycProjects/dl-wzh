# Universal Code Review Checklist

## Correctness
- Does the change satisfy the acceptance criteria?
- Are boundary, empty, duplicate, malformed, and failure cases handled?
- Are invariants preserved across retries, concurrency, and partial failure?
- Are state transitions valid and complete?

## Security and privacy
- Is authorization enforced at the actual operation boundary?
- Are inputs validated and outputs safely encoded?
- Are secrets, personal data, and internal errors protected?
- Are external tools and dependencies scoped to least privilege?

## Maintainability
- Are names, boundaries, and error paths understandable?
- Is the change consistent with repository conventions?
- Is abstraction justified by a real repeated concept or extension point?
- Are comments and documentation accurate?

## Operations and performance
- Are timeouts, retries, resource limits, and cleanup correct?
- Are migrations, rollback, observability, and failure modes addressed?
- Is performance measured where the change affects a hot path?

## Evidence
- What tests actually ran?
- What was not tested and why?
- Does the diff contain unrelated changes, generated artifacts, or secrets?
