# Evals

Each deep-tier skill has three realistic scenarios in `evals/<skill>/evals.json`:

```json
{ "skills": ["roblox-security"], "query": "...", "files": [], "expected_behavior": ["observable, checkable behaviors"] }
```

Run (needs `ANTHROPIC_API_KEY`, or an OpenAI-compatible key for other providers):

```bash
python noxyn.py evals --skill roblox-security --dry-run            # show the plan, no network
python noxyn.py evals --smoke --models opus,sonnet,haiku --grade   # one tiny call per model: checks key and model IDs
python noxyn.py evals --skill roblox-security --models opus,sonnet,haiku --baseline --grade --trials 3
```

`--baseline` also runs each query **without** the skill, so you can see what the skill adds. `--grade` asks a grader model to check each expected behavior against the transcript. Treat LLM grading as a signal and read transcripts; see `skills/agent-evaluation/SKILL.md`.
