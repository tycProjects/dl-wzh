# Model Profiles and Output Quality

Goal: get consistently senior-level output from whichever strong model you run (Claude Opus, Sonnet, and other frontier models), and **measure** it instead of assuming it.

## What this pack can and cannot do
Skills are instructions and checks that load into a model's context. They remove avoidable mistakes, supply domain gotchas, and make verification routine. They **cannot** give a smaller model a frontier model's reasoning, knowledge, or long-horizon reliability, and they cannot make one vendor's model behave like another's. Expect the biggest gains on weaker or faster models and on tasks with sharp domain traps (for example Roblox remotes, DataStores, receipts, payments). Frontier models gain mostly from the verification discipline.

## Four levers
1. **Right skill, loaded fully.** `python noxyn.py route "<task>"` ranks all skills against their trigger-rich descriptions. Read the chosen `SKILL.md` in full.
2. **Quality bar.** `skills/engineering-quality-bar`: scale effort, think first, change surgically, verify with evidence, self-review adversarially, report honestly.
3. **External verification.** Tests, type checkers, linters, schema validators, and reproductions equalize models more than any prompt. Prefer tasks where the model can check itself against something real.
4. **Evals.** 41 deep skills x 3 scenarios in `evals/`. Run with and without the skill on each model you ship and keep only what helps.

## Tier calibration
| Tier | Typical failure | What to do |
|---|---|---|
| Top tier, used as coordinator (Fable-class) | Unmeasured here. Expected risks: cost per token, and delegating work it should do itself or redoing delegated work | Lean instructions: full scope, success criteria, approval gates. Hand broad reading and independent review to Opus subagents and verify their reports (`docs/AGENT_TEAM.md`) |
| Fast / small (for example Haiku-class) | Skips steps, guesses APIs, shallow edge cases | Short tasks, literal checklists, examples, mandatory tool-based verification |
| Balanced (Sonnet-class) | Good defaults, occasional scope creep | Plan-then-implement, self-review pass, minimal diffs |
| Frontier reasoning (Opus-class) | Over-engineering, long outputs | Lean instructions: constraints, success criteria, "smallest change", verification report; use the provider's effort/thinking controls for hard problems |

Profiles and model IDs live in `noxyn.config.json` under `model_profiles`. **Model IDs change; verify them in the provider's current docs** before use, or pass any ID directly with `--models`.

## Compare models and the skill itself (staged live test)
Run this on your own machine. **Never paste an API key into a chat**; set it in your shell only.
```bash
export ANTHROPIC_API_KEY=...                       # your shell only

# 1. Free: see the plan and the number of paid calls
python noxyn.py evals --skill roblox-security --dry-run

# 2. Cheapest real check: one tiny call per model (validates key and model IDs)
python noxyn.py evals --smoke --models opus,sonnet,haiku --grade

# 3. Small first run: 3 skills x 1 case x 2 models, with and without the skill (about 24 calls)
python noxyn.py evals --skill roblox-security --skill prompt-injection-defense --skill agent-harness-security \
    --models sonnet,haiku --baseline --grade --max-cases 1

# 4. Scale up only if step 3 looked sensible: repeat trials, more skills, all tiers
python noxyn.py evals --skill roblox-security --models opus,sonnet,haiku --baseline --grade --trials 3
```
Safeguards: runs over 60 paid calls refuse to start without `--yes` (a full run of every skill on three models is about 1,500 calls); failed calls are reported, excluded from the scores, and make the command exit non-zero.

**Reading results:** the summary shows behaviors passed out of total, per model, with the skill and without it. With three cases of three behaviors per skill, scores are coarse and model output varies, so use `--trials` and **read the transcripts** in `.noxyn/eval-results/` before concluding anything. An LLM grader is a signal, not ground truth. If a skill helps small models but a frontier model scores the same or worse, shorten the skill rather than adding rules.

## Other vendors' models
`run_evals.py` supports any OpenAI-compatible chat endpoint:
```bash
python noxyn.py evals --provider openai --base-url https://api.openai.com/v1 --api-key-env OPENAI_API_KEY --models <model-id> --skill python
```
Many vendors expose compatible endpoints; check each provider's docs for the base URL and model IDs. Coding-agent hosts (Codex, Gemini CLI, Cursor, Copilot, and others) load `AGENTS.md` and, where supported, skills folders; see `adapters/`.

## Status of this build
The validator, router, sync, manifest, audit, and eval runner were exercised locally. The runner's live path (generation, grading, smoke test, spend guard, failure handling, trials) was tested only against a **local mock server**, because this build environment has no API key. **No live model evaluations were run and no benchmark numbers are claimed.** Run the staged test above on your own key to get real numbers.
