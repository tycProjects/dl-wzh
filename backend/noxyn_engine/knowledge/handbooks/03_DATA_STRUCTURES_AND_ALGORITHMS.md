# Data Structures and Algorithms Field Guide

## Choose by workload

Start from the operations the system performs and their frequency: point lookup, ordered traversal, range query, insertion, deletion, prefix match, nearest neighbor, or aggregation. Then consider input size, memory limits, concurrency, and persistence. Do not pick a data structure because it is fashionable.

## Complexity quick reference

| Structure/operation | Typical cost | Notes |
|---|---:|---|
| Array index | O(1) | Insert/delete in middle is O(n) |
| Hash map lookup | Expected O(1) | Worst-case and hash behavior matter |
| Balanced tree search | O(log n) | Maintains ordering |
| Binary heap push/pop | O(log n) | Peek is O(1) |
| Queue push/pop | O(1) | Use deque/ring buffer |
| Graph BFS/DFS | O(V+E) | Adjacency-list representation |
| Binary search | O(log n) | Requires sorted, compatible ordering |

These are broad theoretical guides; implementation and data distribution affect real performance.

## Correctness habits

Write the loop invariant, recursion base case, ordering relation, and termination argument. Avoid integer overflow in midpoint and index calculations. Define how null, duplicate, missing, and malformed values behave. Use stable sorting when equal-key order is part of the contract.

## Graphs

Use BFS for unweighted shortest paths, DFS for reachability and structural analysis, Dijkstra for nonnegative weighted shortest paths, and a topological ordering for directed acyclic dependencies. Negative weights require different algorithms. Detect cycles where they invalidate assumptions.

## Dynamic programming

Define the state, transition, base cases, and evaluation order. Prove that the state captures all information needed for future decisions. Optimize memory only after the recurrence is clear.

## Testing

Use examples plus property-based or fuzz tests where useful. Check boundary sizes, duplicate keys, adversarial input, and invariants. Compare optimized implementations to a simple trusted reference for randomly generated small cases.
