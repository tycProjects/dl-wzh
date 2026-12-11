# Computer Science Foundations

## Computation and representation

A program transforms inputs into outputs while maintaining invariants. Correctness is relative to a specification: identify valid inputs, outputs, side effects, and failure behavior before choosing an implementation. Data representation matters because number ranges, encoding, precision, mutability, and serialization all affect behavior.

## Algorithms and complexity

Use Big-O to describe growth, not to predict wall-clock time precisely. Common classes include constant O(1), logarithmic O(log n), linear O(n), linearithmic O(n log n), quadratic O(n²), and exponential O(2ⁿ). Analyze both time and space, including allocations, I/O, network round trips, and database work. A simple linear scan can outperform a complex index for small inputs; measure realistic workloads.

## Core structures

- Arrays and dynamic arrays: indexed access, contiguous storage, insertion cost depends on position.
- Linked structures: cheap local relinking when node references exist, but poor locality and indexed access.
- Hash maps/sets: expected fast key lookup; hash quality, load, and adversarial inputs matter.
- Trees: ordered lookup, hierarchical representation, and range operations; balance affects complexity.
- Heaps: efficient repeated minimum/maximum extraction.
- Queues/deques: scheduling and breadth-first processing.
- Graphs: model relationships; choose adjacency list or matrix by density and access pattern.

## Algorithm families

Sorting, searching, traversal, dynamic programming, greedy methods, divide-and-conquer, backtracking, and graph algorithms are tools, not goals. State the invariant and prove why the method is correct. Test empty, singleton, duplicate, sorted, reverse-sorted, very large, and invalid inputs where applicable.

## Memory and execution

Understand stack vs heap conceptually, object lifetime, ownership, garbage collection, references, copying, and aliasing. Concurrency introduces interleavings; parallelism introduces simultaneous execution. Protect shared mutable state or design around ownership and message passing.

## Practical method

1. Write the simplest correct baseline.
2. Identify the scale and latency/memory budget.
3. Measure using representative data.
4. Profile the real bottleneck.
5. Change one factor and compare.
6. Keep a regression test or benchmark.
