# Programming Language Engineering

## Language-neutral principles

Prefer explicit contracts, meaningful names, small cohesive functions, bounded side effects, and predictable error handling. Use the type system to make invalid states difficult to represent. Keep parsing and validation near trust boundaries.

## Python

Use virtual environments and a lock or constraints strategy for dependencies. Use `pathlib` for paths, context managers for resource lifetimes, type hints for public interfaces, and tests for behavior. Avoid unsafe shell construction and broad exception swallowing.

## JavaScript and TypeScript

Understand event loop scheduling, promise rejection behavior, module systems, runtime validation, and browser/server differences. TypeScript types disappear at runtime; validate external JSON. Use cancellation and cleanup for asynchronous effects.

## Luau and Roblox

Make the server authoritative for money, inventory, damage, progression, permissions, and purchase entitlements. Treat every remote payload as hostile. Manage connections and instances with explicit lifecycles. Profile on target devices and use DataStore patterns designed for retries and schema evolution.

## Rust, Go, Java, C#, Kotlin, Swift

Understand ownership or garbage collection, error propagation, concurrency model, cancellation, resource cleanup, nullability, and platform lifecycle. Use idiomatic standard libraries before introducing frameworks. Pin and audit dependencies.

## Language selection

Choose based on deployment target, runtime constraints, team expertise, ecosystem maturity, interoperability, performance needs, and maintainability. Benchmark critical paths rather than relying on language stereotypes.
