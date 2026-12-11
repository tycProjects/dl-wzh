# Agent Skills and Model Calibration

## What a skill is
A folder with `SKILL.md` (YAML `name` and `description`, then instructions) plus optional `references/`, `scripts/`, `assets/`. Hosts load only the name and description until a task matches, then load the body, then other files on demand (progressive disclosure).

## Writing skills that work
- The description is the trigger: third person, what it does and when to use it, using the words people actually say. Err slightly toward over-triggering.
- Keep the body lean (under 500 lines, roughly 5,000 tokens). Add only what the model does not already know.
- Put non-obvious gotchas, one concrete example, and the verification step in SKILL.md itself. Move bulk reference to files linked one level deep.
- Match freedom to fragility: guidance for judgment calls, exact scripts for fragile sequences.
- Ground skills in real incidents, schemas, and conventions; generic best-practice text changes little.
- Never hardcode volatile facts (versions, quotas, prices, model IDs); say where to verify.

## Evaluating skills
Write at least three realistic scenarios with observable expected behaviors. Run with and without the skill on every model tier you ship. Prefer deterministic graders, use rubric judges carefully, run multiple trials, and read transcripts. Keep a regression suite.

## Calibrating to the model
Smaller or faster models need explicit steps, examples, and tool-based verification. Frontier reasoning models need constraints and success criteria, and tend to over-build unless told to make minimal changes. Use the provider's effort or thinking controls for hard problems. See `docs/MODEL_PROFILES.md`.

## Security
Treat third-party skills like dependencies: pin, read everything, sandbox scripts, screen with `python noxyn.py lint --security`.
