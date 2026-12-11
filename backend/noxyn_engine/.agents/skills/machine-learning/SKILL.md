---
name: machine-learning
description: "Builds and fine-tunes ML and LLM models with leak-free data splits, baselines, reproducible training, valid evaluation, and deployment monitoring, including Colab/T4-class GPU constraints. Use when preparing datasets (JSONL), training or fine-tuning (LoRA/QLoRA), evaluating models, debugging overfitting or poor accuracy, or planning an ML pipeline."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "AI & Agents"
---

# Machine Learning

## Core moves
1. **Define the task and metric** before modeling; the metric must match the real objective. Start with a trivial baseline (majority class, prompt-only model, heuristic).
2. **Split first, preprocess after:** train/validation/test, grouped by entity or time where leakage is possible (same user, same document, near-duplicates). Deduplicate across splits.
3. **Inspect the data:** label noise, class balance, length distributions, formatting inconsistencies, contamination of validation by training examples.
4. **Fine-tuning LLMs:** quality over quantity (clean, consistent examples in the exact format you will use at inference); consistent chat/instruction template; hold out a validation set; prefer parameter-efficient methods (LoRA/QLoRA) when memory is limited; compare against the un-tuned model with prompting before declaring success.
5. **Watch training vs validation loss.** Validation rising while training falls means overfitting: fewer epochs, more data, lower rate, regularization.
6. **Reproducibility:** fixed seeds, pinned library versions, logged hyperparameters and data hashes, saved checkpoints.
7. **Evaluate on held-out data and real prompts**, including failure cases and safety/regression prompts; report variance, not a single number.

## Colab / small-GPU gotchas
- A free-tier T4 (16 GB, no bfloat16 support) usually needs fp16, 4-bit quantization, gradient checkpointing, small micro-batches with gradient accumulation, and short sequence lengths.
- Sessions disconnect: save checkpoints and adapters to persistent storage (Drive) every N steps and make training resumable.
- Out-of-memory: lower sequence length and batch size first; verify memory after each change.
- Validate dataset files before a long run: every line parses as JSON, required keys exist, no empty targets, token lengths within limits.

## Verify
Report: dataset sizes and split method, baseline score, tuned score on held-out data, seed variance if available, and what was not evaluated.
