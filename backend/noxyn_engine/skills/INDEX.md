# NØXYN Skill Library

**126 skills** (41 deep, 82 standard). Deep skills carry worked patterns, gotchas, verification steps, and evals. Find the right one with `python noxyn.py route "<request>"`.

## AI & Agents

- [agent-evaluation](./agent-evaluation/SKILL.md) (deep): Measures whether an AI agent or prompt reliably completes tasks using task sets, deterministic graders, rubric/LLM judges, repeated trials, and transcript review.
- [agent-harness-design](./agent-harness-design/SKILL.md) (deep): Chooses the right surface for each agent capability (skill, subagent, hook, rule, command, or MCP server) and designs installs that are portable, small, and reversible.
- [agent-harness-security](./agent-harness-security/SKILL.md) (deep): Hardens the runtime around an AI coding agent: separate identities, sandboxing, permission deny-lists, approval gates, logging, kill switches, memory hygiene, and audits of hooks, MCP definitions, env overrides, and instruction files.
- [agentic-workflows](./agentic-workflows/SKILL.md) (deep): Designs bounded tool-using agent workflows with observable state, human approval gates, and recovery paths.
- [context-engineering](./context-engineering/SKILL.md) (deep): Manages an agent's context window as a budget: what is always loaded versus loaded on demand, when to compact or restart, notes and handoff files, subagent isolation, MCP and tool-schema cost, and model routing.
- [machine-learning](./machine-learning/SKILL.md) (deep): Builds and fine-tunes ML and LLM models with leak-free data splits, baselines, reproducible training, valid evaluation, and deployment monitoring, including Colab/T4-class GPU constraints.
- [mcp-integration](./mcp-integration/SKILL.md) (deep): Connects AI tools through MCP servers with explicit schemas, least-privilege scopes, safe confirmation of side effects, and trust boundaries.
- [multi-agent-orchestration](./multi-agent-orchestration/SKILL.md) (deep): Splits work across multiple agents with explicit task envelopes, non-overlapping write ownership, independent verification, and controlled integration.
- [prompt-engineering](./prompt-engineering/SKILL.md) (deep): Writes, reviews, and tests prompts and system instructions so they work across model tiers: clear goal, context, constraints, output format, examples, and an eval loop.
- [prompt-injection-defense](./prompt-injection-defense/SKILL.md) (deep): Keeps untrusted content from controlling an AI agent's tools, data, or behavior: trust boundaries, least privilege, egress control, human approval, and adversarial testing.
- [session-learning](./session-learning/SKILL.md) (deep): Turns agent sessions into durable, reviewed knowledge: captures corrections, conventions, working commands, and pitfalls as evidenced lesson cards, then promotes the proven ones into memory, instructions, or skills and prunes the rest.
- [skill-authoring](./skill-authoring/SKILL.md) (deep): Creates, audits, and improves Agent Skills (SKILL.md) that trigger reliably and stay lean: names, trigger-rich descriptions, progressive disclosure, scripts, and evals.
- [skill-vetting](./skill-vetting/SKILL.md) (deep): Reviews third-party or AI-generated skills, plugins, and MCP servers for security and licensing before they are installed: hidden instructions, risky scripts, exfiltration, excessive permissions, and unclear provenance.

## Backend, Data & APIs

- [api-design](./api-design/SKILL.md): Designs stable, discoverable, evolvable interfaces between systems.
- [backend](./backend/SKILL.md): Builds reliable server-side application logic and integration layers.
- [caching](./caching/SKILL.md): Uses caches to reduce repeated work without serving stale or cross-user data.
- [content-management](./content-management/SKILL.md): Models editorial content and publishing workflows with clear roles and states.
- [data-analysis](./data-analysis/SKILL.md): Turns data into defensible answers through cleaning, analysis, and uncertainty checks.
- [data-engineering](./data-engineering/SKILL.md): Builds dependable pipelines for ingesting, transforming, and serving data.
- [data-modeling](./data-modeling/SKILL.md): Represents domain facts with schemas that support integrity and useful queries.
- [data-visualization](./data-visualization/SKILL.md): Presents data so readers can compare values and understand uncertainty.
- [database](./database/SKILL.md): Models, queries, migrates, and operates persistent data safely.
- [django](./django/SKILL.md): Builds Django applications with explicit models, permissions, migrations, and deployment practices.
- [event-driven-systems](./event-driven-systems/SKILL.md): Designs event flows for decoupled components without losing ordering or consistency.
- [graphql](./graphql/SKILL.md): Designs GraphQL schemas and resolvers that are safe, efficient, and evolvable.
- [nodejs](./nodejs/SKILL.md): Builds Node.js services with correct async control, resource limits, and security.
- [nosql](./nosql/SKILL.md): Chooses and models non-relational stores according to access patterns and consistency needs.
- [php](./php/SKILL.md): Builds PHP applications with strict input, output, and dependency practices.
- [postgres](./postgres/SKILL.md): Uses PostgreSQL features with attention to plans, transactions, and operational safety.
- [rest-api](./rest-api/SKILL.md): Builds HTTP APIs with predictable resources, semantics, and compatibility.
- [sql](./sql/SKILL.md): Writes correct, efficient SQL and reasons about relational semantics.
- [wordpress](./wordpress/SKILL.md): Maintains WordPress sites with secure extensions, updates, and content workflows.

## DevOps & Reliability

- [build-systems](./build-systems/SKILL.md): Makes builds deterministic, incremental, and diagnosable.
- [cloud-infrastructure](./cloud-infrastructure/SKILL.md): Designs, configures, and operates cloud resources with repeatability (AWS, GCP, Azure).
- [configuration-management](./configuration-management/SKILL.md): Makes configuration explicit, validated, and environment-aware.
- [devops-ci](./devops-ci/SKILL.md): Automates repeatable build, test, and delivery workflows.
- [docker-containers](./docker-containers/SKILL.md): Builds small, reproducible, secure container images and runtime configurations.
- [feature-flags](./feature-flags/SKILL.md): Releases functionality progressively with explicit ownership and cleanup.
- [infrastructure-as-code](./infrastructure-as-code/SKILL.md): Manages infrastructure declaratively with reviewed, repeatable changes (Terraform, Pulumi, CloudFormation).
- [logging-observability](./logging-observability/SKILL.md): Makes system behavior explainable through logs, metrics, traces, and alerts.
- [monitoring-alerting](./monitoring-alerting/SKILL.md): Detects user-impacting failures with actionable signals and owned alerts.
- [release-management](./release-management/SKILL.md): Prepares, publishes, and rolls out changes with traceability and recovery.
- [reliability-engineering](./reliability-engineering/SKILL.md): Designs systems to meet availability and recovery objectives under failure.
- [sre-incident-response](./sre-incident-response/SKILL.md): Responds to incidents with role clarity, containment, and learning.
- [versioning-release](./versioning-release/SKILL.md): Versions interfaces and artifacts so users can upgrade safely.

## Engineering Practice

- [algorithms-data-structures](./algorithms-data-structures/SKILL.md): Selects data structures and algorithms by constraints, complexity, and correctness.
- [architecture](./architecture/SKILL.md): Chooses system boundaries and dependencies that stay understandable as they grow.
- [architecture-review](./architecture-review/SKILL.md): Challenges architecture decisions before expensive implementation or migration.
- [automation-scripting](./automation-scripting/SKILL.md): Automates repetitive work with safe inputs, repeatability, and clear failure output.
- [clean-code](./clean-code/SKILL.md): Improves readability by making intent, boundaries, and behavior obvious.
- [cli-design](./cli-design/SKILL.md): Designs command-line tools that are discoverable, scriptable, and safe.
- [code-generation](./code-generation/SKILL.md): Generates code that fits repository conventions and remains verifiable.
- [code-migration](./code-migration/SKILL.md): Moves code or data between APIs, frameworks, languages, or schemas with controlled risk.
- [code-review](./code-review/SKILL.md) (deep): Reviews changes for correctness, security, data integrity, compatibility, tests, and maintainability with prioritized, actionable findings.
- [concurrency-parallelism](./concurrency-parallelism/SKILL.md): Coordinates asynchronous and parallel work without races or deadlocks.
- [debugging](./debugging/SKILL.md) (deep): Finds root causes through evidence-driven reproduction, isolation, and verification instead of guessing.
- [developer-experience](./developer-experience/SKILL.md): Reduces friction for building, testing, debugging, and onboarding.
- [documentation](./documentation/SKILL.md): Creates documentation that helps a new reader complete a real task.
- [engineering-quality-bar](./engineering-quality-bar/SKILL.md) (deep): Applies a pre-delivery quality gate to substantial work: requirement trace, verification evidence, adversarial self-review, honest reporting, and calibration for the model tier in use.
- [error-handling](./error-handling/SKILL.md): Represents failures consistently and preserves useful diagnostic context.
- [git-workflow](./git-workflow/SKILL.md) (deep): Uses version control for traceable, reversible collaboration: small commits, clear messages, safe branching, rebasing, bisecting, and recovery.
- [performance](./performance/SKILL.md): Improves latency, throughput, memory, and responsiveness using measurements.
- [performance-profiling](./performance-profiling/SKILL.md): Collects representative profiles and optimizes measured bottlenecks.
- [refactor](./refactor/SKILL.md): Improves structure while preserving observable behavior.
- [requirements-analysis](./requirements-analysis/SKILL.md) (deep): Turns an ambiguous request into verifiable scope, assumptions, and acceptance criteria before building.
- [search-first](./search-first/SKILL.md) (deep): Researches before building: search the repository, installed dependencies, standard library, and official docs, then vet external libraries, and decide adopt, extend, or build with a recorded reason.
- [tdd-workflow](./tdd-workflow/SKILL.md) (deep): Runs gated test-driven development with recorded evidence: define the interface, write a failing test and show it fail for the right reason, implement the minimum, refactor, then run the wider suite and an independent review.
- [technical-interview](./technical-interview/SKILL.md): Solves engineering problems by clarifying constraints and explaining trade-offs.
- [technical-writing](./technical-writing/SKILL.md): Explains technical systems accurately for a defined audience and task.
- [testing-qa](./testing-qa/SKILL.md) (deep): Provides confidence through layered, repeatable tests: unit, integration, contract, end-to-end, and exploratory checks that fail for the right reasons.
- [verification-loop](./verification-loop/SKILL.md) (deep): Defines and runs staged verification gates for a change: format and lint, types, build, unit tests, integration or end-to-end, security checks, diff review, and independent review, with a recorded pass or fail for each.

## Languages & Platforms

- [android-development](./android-development/SKILL.md): Builds Android apps with lifecycle-aware state, permissions, and device compatibility (Kotlin, Jetpack Compose, ViewModel, Room, WorkManager).
- [bash-shell](./bash-shell/SKILL.md): Writes portable shell automation with careful quoting and error handling.
- [dotnet-csharp](./dotnet-csharp/SKILL.md): Builds .NET services and applications with clear dependency, async, and type boundaries.
- [embedded-iot](./embedded-iot/SKILL.md): Builds connected device software with resource, reliability, and physical-safety constraints.
- [functional-programming](./functional-programming/SKILL.md): Uses pure functions and explicit data flow to reduce hidden state.
- [java](./java/SKILL.md): Builds maintainable Java systems with clear object boundaries and concurrency behavior.
- [javascript-typescript](./javascript-typescript/SKILL.md) (deep): Writes maintainable, type-safe JavaScript and TypeScript with correct async behavior, validated boundaries, and secure patterns for browser and Node.
- [kotlin](./kotlin/SKILL.md): Uses Kotlin language features to model nullability, concurrency, and domain state explicitly.
- [linux](./linux/SKILL.md): Operates Linux systems through process, filesystem, permissions, and service fundamentals.
- [mobile-architecture](./mobile-architecture/SKILL.md): Structures mobile apps around lifecycle, offline state, navigation, and platform contracts.
- [python](./python/SKILL.md) (deep): Writes clear, tested, secure Python with type hints, explicit boundaries, safe I/O, and maintainable packaging.
- [rust](./rust/SKILL.md): Writes Rust with explicit ownership, error propagation, and safe concurrency.
- [swift-ios](./swift-ios/SKILL.md): Builds iOS software with lifecycle, concurrency, and privacy controls.

## Other

- [luau-debugger](./luau-debugger/SKILL.md): Use when diagnosing Luau errors, Roblox runtime bugs, replication issues, memory leaks, or performance regressions..
- [opus-flagship](./opus-flagship/SKILL.md): Use when handling complex engineering tasks that need high-quality planning, implementation, testing, and adversarial review across multiple files or systems..
- [roblox-specialist](./roblox-specialist/SKILL.md): Use when planning, building, debugging, securing, or optimizing Roblox games with Luau and Roblox platform systems..

## Product & Commerce

- [e-commerce](./e-commerce/SKILL.md) (deep): Builds product discovery, cart, checkout, inventory, and order lifecycle systems that stay correct under concurrency, with Shopify-aware guidance.
- [fintech](./fintech/SKILL.md): Builds financial workflows with auditability, reconciliation, and strict correctness.
- [payments-commerce](./payments-commerce/SKILL.md) (deep): Integrates payments and orders with correctness, idempotency, privacy, and reconciliation.
- [product-management](./product-management/SKILL.md): Connects user needs, business outcomes, and engineering priorities.

## Roblox & Games

- [game-ai](./game-ai/SKILL.md): Builds game agents and NPC behaviors that are testable and legible.
- [game-design](./game-design/SKILL.md) (deep): Designs engaging, understandable game loops with fair progression, clear feedback, and testable hypotheses.
- [game-economy](./game-economy/SKILL.md) (deep): Balances game currencies, sources, sinks, progression pacing, trading, and anti-inflation controls using simulation and telemetry.
- [game-physics](./game-physics/SKILL.md): Implements physics interactions with stable simulation and clear ownership.
- [game-production](./game-production/SKILL.md): Coordinates game scope, milestones, content, quality, and release readiness.
- [luau-debugging](./luau-debugging/SKILL.md) (deep): Diagnoses Roblox and Luau runtime issues by narrowing scope and inspecting real state: nil indexing, infinite yield, replication timing, duplicate listeners, silent handler errors.
- [roblox-datastores](./roblox-datastores/SKILL.md) (deep): Persists Roblox player and world data without loss or duplication using UpdateAsync, bounded retries, session locking, schema versions, and safe shutdown saves.
- [roblox-engineering](./roblox-engineering/SKILL.md) (deep): Coordinates end-to-end Roblox work: inspects the place, plans server/client split, implements Luau, verifies in Studio, and reports exactly what was and was not tested.
- [roblox-luau](./roblox-luau/SKILL.md) (deep): Writes idiomatic, strictly typed Luau for Roblox with correct scheduling, lifecycle handling, and cleanup.
- [roblox-monetization](./roblox-monetization/SKILL.md) (deep): Implements Roblox purchases correctly and ethically: developer products, game passes, receipt processing, idempotent grants, and transparent offers.
- [roblox-networking](./roblox-networking/SKILL.md) (deep): Designs efficient, ordered, secure client-server communication in Roblox with RemoteEvents, RemoteFunctions, UnreliableRemoteEvents, attributes, and replication-aware patterns.
- [roblox-performance](./roblox-performance/SKILL.md) (deep): Finds and fixes Roblox performance problems with MicroProfiler, Developer Console, streaming, part/physics budgets, and Parallel Luau.
- [roblox-security](./roblox-security/SKILL.md) (deep): Hardens Roblox games against exploiters with server-authoritative validation, remote hardening, rate limits, and backdoor review.
- [roblox-testing](./roblox-testing/SKILL.md) (deep): Tests Roblox systems deterministically across server and client boundaries with Studio multi-client sessions, latency simulation, unit tests, static analysis, and exploit-focused cases.
- [roblox-ui](./roblox-ui/SKILL.md) (deep): Builds responsive, accessible Roblox UI that works on phone, tablet, console, and desktop.
- [unity](./unity/SKILL.md): Builds Unity projects with explicit scene, asset, and performance boundaries.
- [unreal-engine](./unreal-engine/SKILL.md): Builds Unreal projects with clear gameplay framework, asset, and profiling practices.

## Security & Privacy

- [application-security](./application-security/SKILL.md) (deep): Integrates security into design, code, and release: threat-aware design, input validation, authorization, secrets handling, dependency hygiene, and secure defaults.
- [auth-security](./auth-security/SKILL.md): Protects identity, sessions, permissions, secrets, and authorization decisions.
- [cryptography-fundamentals](./cryptography-fundamentals/SKILL.md): Uses established cryptographic primitives correctly and manages keys safely.
- [oauth-oidc](./oauth-oidc/SKILL.md): Integrates delegated identity with correct redirect, scope, and token handling.
- [privacy-data](./privacy-data/SKILL.md): Handles personal and sensitive data with minimization and controlled lifecycle.
- [threat-modeling](./threat-modeling/SKILL.md): Identifies assets, actors, trust boundaries, abuse cases, and mitigations.
- [web-security](./web-security/SKILL.md) (deep): Protects web applications against browser and HTTP-layer threats: XSS, CSRF, CORS mistakes, session/cookie issues, clickjacking, injection, and insecure headers.
- [zero-trust](./zero-trust/SKILL.md): Applies explicit identity, device, and resource authorization rather than network trust.

## Web & Frontend

- [accessibility](./accessibility/SKILL.md): Builds and audits interfaces for keyboard, screen-reader, low-vision, motor, and cognitive accessibility against WCAG 2.2 AA.
- [css-layout](./css-layout/SKILL.md): Creates robust layouts that adapt to content, viewport, and user settings (flexbox, grid, container queries).
- [design-systems](./design-systems/SKILL.md): Creates reusable interface rules, tokens, and components with governance.
- [frontend](./frontend/SKILL.md) (deep): Builds responsive, accessible, resilient client UIs with clear state boundaries, loading/empty/error states, and good Core Web Vitals.
- [html-semantic](./html-semantic/SKILL.md): Uses HTML elements according to meaning and interaction behavior.
- [react](./react/SKILL.md): Builds React interfaces with predictable state, component boundaries, and effects.
- [state-management](./state-management/SKILL.md): Models application state so transitions and ownership are explicit.
- [ui-ux](./ui-ux/SKILL.md): Designs interaction flows that help users understand choices and recover from errors.
- [web-performance](./web-performance/SKILL.md): Improves loading and interaction performance across real devices and networks.
- [websockets](./websockets/SKILL.md): Builds real-time bidirectional communication with flow control and reconnect safety.
