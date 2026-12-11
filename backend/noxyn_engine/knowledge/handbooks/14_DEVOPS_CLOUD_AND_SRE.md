# DevOps, Cloud, and SRE

## Build and delivery

Automate tests and builds in a reproducible pipeline. Pin important dependencies, protect secrets, use least-privilege CI identities, and separate untrusted pull-request validation from privileged deployment. Promote the same artifact across environments where possible.

## Infrastructure as code

Review plans before applying changes. Protect state, avoid manual drift, validate policy, and use explicit ownership. Production changes should have a blast-radius assessment and recovery plan.

## Reliability

Define service-level indicators and objectives around user experience. Use error budgets to inform release risk. Alerts should be actionable, owned, deduplicated, and tied to runbooks. Avoid alerting on every individual exception.

## Incident response

Declare severity, assign an incident commander, establish a timeline, communicate impact, contain the issue, and preserve evidence. Prefer reversible mitigations. After recovery, run a blameless review that records contributing conditions and tracks corrective actions to closure.

## Cost and capacity

Measure utilization and cost by workload. Set budgets and alerts. Load test expected peaks and failure scenarios. Use autoscaling only with a known bottleneck and safe capacity limits.
