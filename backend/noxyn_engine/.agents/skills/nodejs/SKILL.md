---
name: nodejs
description: "Builds Node.js services with correct async control, resource limits, and security. Use when writing Node servers, streams, workers, npm packages, or diagnosing event-loop blocking, memory leaks, and unhandled rejections."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Node.js

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Never block the event loop with sync CPU or filesystem work; use streams and worker threads.
- Handle `unhandledRejection`, shut down gracefully on SIGTERM (stop accepting, drain, close), and set timeouts on outbound calls.
- Use streams with backpressure for large payloads; validate environment variables at startup.

## Checklist
- [ ] Event loop.
- [ ] Stream backpressure.
- [ ] Validation.
- [ ] Dependency hygiene.
- [ ] Shutdown.
- [ ] Process signals.

## Common failure modes
- Blocking event loop.
- Unbounded promise fanout.
- Unhandled rejections.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
