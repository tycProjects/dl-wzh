---
name: dotnet-csharp
description: "Builds .NET services and applications with clear dependency, async, and type boundaries. Use when writing C#, ASP.NET Core, EF Core, dependency injection, async/await, or nullable-reference-type code."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# .NET and C#

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Go async all the way; avoid `.Result`/`.Wait()` which can deadlock.
- Match dependency-injection lifetimes (a singleton must not capture a scoped service); dispose `IDisposable`s.
- EF Core: watch N+1, use `AsNoTracking` for read-only queries; enable nullable reference types.

## Checklist
- [ ] Nullable reference types.
- [ ] Async cancellation.
- [ ] Di scope.
- [ ] Validation.
- [ ] Logging.
- [ ] Config.
- [ ] Tests.

## Common failure modes
- Blocking async.
- Captive dependencies.
- Broad exception catches.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
