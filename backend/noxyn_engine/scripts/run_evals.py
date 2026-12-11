#!/usr/bin/env python3
"""Run skill evals across models, with and without the skill. Standard library only.

  python scripts/run_evals.py --skill roblox-security --dry-run
  python scripts/run_evals.py --skill roblox-security --models opus,sonnet,haiku --baseline --grade

Providers:
  anthropic (default)  needs ANTHROPIC_API_KEY
  openai               any OpenAI-compatible /chat/completions endpoint:
                       --provider openai --base-url https://api.openai.com/v1 --api-key-env OPENAI_API_KEY

Model aliases come from noxyn.config.json -> model_profiles. Verify model IDs against the
provider's current docs; IDs change. Live calls cost money: start with --dry-run.
"""
import argparse
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
from skilllib import read_skill  # noqa: E402


def load_config():
    return json.loads((ROOT / "noxyn.config.json").read_text(encoding="utf-8"))


def resolve_model(alias, cfg):
    prof = cfg.get("model_profiles", {})
    return prof.get(alias, {}).get("model_id", alias)


def http_json(url, headers, payload, timeout=180):
    req = urllib.request.Request(url, data=json.dumps(payload).encode(), headers=headers, method="POST")
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                return json.loads(r.read().decode())
        except urllib.error.HTTPError as e:
            if e.code in (429, 500, 502, 503, 529) and attempt < 3:
                time.sleep(2 ** attempt * 2)
                continue
            raise RuntimeError(f"HTTP {e.code}: {e.read().decode()[:300]}")
    raise RuntimeError("unreachable")


def complete(provider, base_url, key, model, system, user, max_tokens=2000):
    if provider == "anthropic":
        body = {"model": model, "max_tokens": max_tokens, "messages": [{"role": "user", "content": user}]}
        if system:
            body["system"] = system
        out = http_json(f"{base_url.rstrip('/')}/v1/messages",
                        {"x-api-key": key, "anthropic-version": "2023-06-01", "content-type": "application/json"}, body)
        return "".join(b.get("text", "") for b in out.get("content", []))
    msgs = ([{"role": "system", "content": system}] if system else []) + [{"role": "user", "content": user}]
    out = http_json(f"{base_url.rstrip('/')}/chat/completions",
                    {"Authorization": f"Bearer {key}", "content-type": "application/json"},
                    {"model": model, "messages": msgs, "max_tokens": max_tokens})
    return out["choices"][0]["message"]["content"]


def grade(provider, base_url, key, grader_model, query, answer, behaviors):
    prompt = (
        "You are a strict evaluator. Decide for each expected behavior whether the RESPONSE clearly shows it.\n"
        "Return ONLY JSON: {\"results\": [{\"behavior\": str, \"pass\": bool, \"evidence\": str}]}\n\n"
        f"<task>{query}</task>\n<response>{answer}</response>\n<expected_behaviors>{json.dumps(behaviors)}</expected_behaviors>"
    )
    raw = complete(provider, base_url, key, grader_model, "", prompt, 1200)
    m = re.search(r"\{.*\}", raw, re.S)
    try:
        return json.loads(m.group(0))["results"]
    except Exception:
        return [{"behavior": b, "pass": False, "evidence": "grader output unparseable"} for b in behaviors]


def main(argv=None):
    cfg = load_config()
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--skill", action="append", help="skill name (repeatable); default: all with evals")
    ap.add_argument("--models", default="sonnet", help="comma-separated aliases or model IDs")
    ap.add_argument("--grader", default=None, help="alias/model ID for grading (default: first profile marked grader)")
    ap.add_argument("--baseline", action="store_true", help="also run without the skill")
    ap.add_argument("--grade", action="store_true", help="grade expected behaviors with a grader model")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--smoke", action="store_true", help="make one tiny call per model to check key and model IDs, then stop")
    ap.add_argument("--yes", action="store_true", help="allow runs of more than 60 paid API calls")
    ap.add_argument("--provider", default="anthropic", choices=["anthropic", "openai"])
    ap.add_argument("--base-url", default=None)
    ap.add_argument("--api-key-env", default=None)
    ap.add_argument("--out", default=str(ROOT / ".noxyn" / "eval-results"))
    ap.add_argument("--max-cases", type=int, default=0)
    ap.add_argument("--trials", type=int, default=1, help="repeat each case N times (model output varies between runs)")
    a = ap.parse_args(argv)

    base_url = a.base_url or ("https://api.anthropic.com" if a.provider == "anthropic" else "https://api.openai.com/v1")
    key_env = a.api_key_env or ("ANTHROPIC_API_KEY" if a.provider == "anthropic" else "OPENAI_API_KEY")
    skills = a.skill or sorted(p.parent.name for p in (ROOT / "evals").glob("*/evals.json"))
    models = [resolve_model(m.strip(), cfg) for m in a.models.split(",") if m.strip()]
    grader = resolve_model(a.grader, cfg) if a.grader else next(
        (v["model_id"] for v in cfg.get("model_profiles", {}).values() if v.get("grader")), models[0])
    configs = [("with_skill", True)] + ([("baseline", False)] if a.baseline else [])

    plan, calls = [], 0
    for s in skills:
        ef = ROOT / "evals" / s / "evals.json"
        if not ef.exists():
            print(f"skip {s}: no evals.json")
            continue
        meta, body = read_skill(ROOT / "skills" / s / "SKILL.md")
        cases = json.loads(ef.read_text(encoding="utf-8"))
        if a.max_cases:
            cases = cases[: a.max_cases]
        for i, c in enumerate(cases):
            for m in models:
                for label, use in configs:
                    for t in range(max(1, a.trials)):
                        plan.append((s, i, c, m, label, use, body, t))
                        calls += 1 + (1 if a.grade else 0)
    print(f"Plan: {len(skills)} skills, {len(plan)} generations, ~{calls} API calls, models={models}, grader={grader if a.grade else 'n/a'}")
    if a.dry_run:
        for s, i, c, m, label, use, body, t in plan[:10]:
            print(f"  [{s}#{i}] {m} {label}: system={'%d chars' % len(body) if use else 'none'} query={c['query'][:60]!r}")
        if len(plan) > 10:
            print(f"  ... {len(plan) - 10} more")
        print("Dry run only. No network calls made.")
        return 0
    key = os.environ.get(key_env)
    if not key:
        print(f"Set {key_env} to run live evals (or use --dry-run).")
        return 2
    if a.smoke:
        ok = True
        for m in dict.fromkeys(models + ([grader] if a.grade else [])):
            try:
                r = complete(a.provider, base_url, key, m, "", "Reply with the single word OK.", 16)
                print(f"smoke {m}: {'ok' if r.strip() else 'EMPTY REPLY'}")
                ok = ok and bool(r.strip())
            except Exception as e:  # noqa: BLE001
                print(f"smoke {m}: FAILED ({e})")
                ok = False
        print("Smoke test passed." if ok else "Smoke test failed: check the API key and the model IDs in noxyn.config.json (--models also accepts raw IDs).")
        return 0 if ok else 3
    if len(plan) > 60 and not a.yes:
        print(f"Refusing to start about {calls} paid API calls without --yes. "
              "Start smaller: --skill <name> --max-cases 1, fewer --models, or run --smoke first.")
        return 2
    out = Path(a.out) / time.strftime("%Y%m%d-%H%M%S")
    out.mkdir(parents=True, exist_ok=True)
    rows, errors, first_error = [], 0, ""
    for s, i, c, m, label, use, body, t in plan:
        system = f"Follow this skill when relevant:\n\n{body}" if use else ""
        try:
            ans = complete(a.provider, base_url, key, m, system, c["query"])
        except Exception as e:  # keep going; record the failure
            ans = f"[ERROR] {e}"
            errors += 1
            first_error = first_error or str(e)
        res = grade(a.provider, base_url, key, grader, c["query"], ans, c["expected_behavior"]) if a.grade and not ans.startswith("[ERROR]") else []
        passed = sum(1 for r in res if r.get("pass"))
        rows.append({"skill": s, "case": i, "trial": t, "model": m, "config": label, "passed": passed, "total": len(c["expected_behavior"]), "graded": bool(res)})
        (out / f"{s}-{i}-{m}-{label}-t{t}.json").write_text(json.dumps({"query": c["query"], "answer": ans, "grading": res}, indent=2, ensure_ascii=False), encoding="utf-8")
        status = "ERROR" if ans.startswith("[ERROR]") else (f"{passed}/{len(c['expected_behavior'])}" if res else "done")
        print(f"{s}#{i} t{t} {m} {label}: {status}")
    (out / "summary.json").write_text(json.dumps(rows, indent=2), encoding="utf-8")
    if a.grade:
        print("\nSummary (behaviors passed / total):")
        agg = {}
        for r in (x for x in rows if x["graded"]):
            k = (r["model"], r["config"])
            p, t = agg.get(k, (0, 0))
            agg[k] = (p + r["passed"], t + r["total"])
        for (m, cfgname), (p, t) in sorted(agg.items()):
            print(f"  {m:28} {cfgname:11} {p}/{t} ({100 * p // max(t, 1)}%)")
    print(f"Transcripts: {out}")
    if errors:
        print(f"\nWARNING: {errors} of {len(plan)} generations failed. First error: {first_error[:200]}")
        print("Run with --smoke to check the API key and model IDs. Failed cases are excluded from the summary above.")
        return 3 if errors == len(plan) else 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
