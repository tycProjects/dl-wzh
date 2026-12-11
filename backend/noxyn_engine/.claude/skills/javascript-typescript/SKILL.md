---
name: javascript-typescript
description: "Writes maintainable, type-safe JavaScript and TypeScript with correct async behavior, validated boundaries, and secure patterns for browser and Node. Use when writing or reviewing JS/TS, fixing async or typing bugs, configuring tsconfig/ESLint, handling fetch/JSON, or debugging undefined/NaN/promise issues."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Languages & Platforms"
---

# JavaScript and TypeScript

## Core moves
- TypeScript `strict: true` (consider `noUncheckedIndexedAccess`); prefer `unknown` over `any`; narrow with type guards; validate external data at runtime (schema library) because types vanish at runtime.
- `const` by default, immutable updates, small pure functions, explicit return types on exported functions.
- Async: `await` in sequence only when order matters; use `Promise.all`/`allSettled` for independent work; always handle rejections; `AbortController` for timeouts and cancellation.
- `fetch` does not reject on HTTP errors: check `response.ok` and parse errors.
- Money as integer minor units; dates via a library or `Temporal` where available; always specify time zones.
- Modules: pick ESM or CJS deliberately and keep tooling consistent; commit the lockfile.

## Gotchas
- `==` coercion, `NaN !== NaN`, `typeof null === "object"`, float arithmetic, `parseInt` without radix, array `sort` default string comparison.
- Stale closures in React hooks; forgotten event-listener or timer cleanup.
- Unhandled promise rejections crash Node processes; floating (un-awaited) promises hide errors.
- Prototype pollution from merging untrusted objects; `eval`/`new Function`; `innerHTML` with untrusted text.
- Blocking the event loop with heavy sync work in Node.
- Optional chaining hides logic errors; do not use it to paper over invalid states.

## Verify
Run `tsc --noEmit`, ESLint, and the test suite; exercise failure paths (network error, bad JSON, timeout).
