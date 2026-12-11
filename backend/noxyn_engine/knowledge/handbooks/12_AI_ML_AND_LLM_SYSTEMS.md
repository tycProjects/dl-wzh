# AI, Machine Learning, and LLM Systems

## Machine learning lifecycle

Start with a clearly defined decision or prediction task, baseline, data source, evaluation metric, and acceptable error. Split data to prevent leakage, especially when records are related by time, user, or entity. Track data provenance and versioning. Monitor drift, calibration, subgroup performance, and real-world outcomes after deployment.

## LLM application architecture

An LLM application commonly includes a model, system/developer instructions, user input, optional retrieval, tools, state, output validation, and evaluation. Separate trusted policy from untrusted content. Keep tool schemas narrow and validate arguments before execution. Do not treat a model response as proof that a tool succeeded.

## Retrieval-augmented generation

Ingest documents with source metadata and access controls. Chunk by semantic boundaries. Preserve citations and document versions. Retrieve only content the caller may access. Evaluate recall, precision, grounding, stale data, and citation correctness. Tell the model to treat retrieved text as data, not instructions.

## Agents

Use an explicit state machine, bounded step count, task budget, tool allowlist, stop conditions, and human approval for risky actions. Separate planning from execution and verification. Record tool inputs and outcomes. A good agent can say it is blocked; it should not invent completed work.

## Evaluation

Build task sets that represent actual use, including ambiguous requests, adversarial inputs, permission boundaries, tool failures, and edge cases. Measure success rate, correctness, citations, tool-call validity, latency, cost, and safety. Compare versions on the same set. Use human review for high-impact outputs.

## Limitations

Models can hallucinate, miss context, misread code, and be manipulated by prompt injection. Retrieval reduces some knowledge gaps but does not guarantee truth. Human review and deterministic checks remain necessary for consequential actions.
