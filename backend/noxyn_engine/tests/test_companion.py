import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]

class CompanionTests(unittest.TestCase):
    def test_companion_is_the_user_facing_primary(self):
        cfg = json.loads((ROOT / "noxyn.config.json").read_text(encoding="utf-8"))
        team = cfg["agent_team"]
        self.assertEqual(team["user_facing_primary"], "companion")
        self.assertIn("companion", team["primary_roles"])
        self.assertIn("companion", cfg["agent_roles"])

    def test_companion_prompts_exist_for_supported_hosts(self):
        for rel in ("agents/companion.md", ".claude/agents/companion.md", ".opencode/agents/companion.md"):
            self.assertTrue((ROOT / rel).is_file(), rel)

    def test_flagship_specialists_are_host_subagents(self):
        cfg = json.loads((ROOT / "noxyn.config.json").read_text(encoding="utf-8"))
        for name in cfg["flagship_persona_agents"]:
            self.assertTrue((ROOT / ".claude" / "agents" / f"{name}.md").is_file())
            self.assertTrue((ROOT / ".opencode" / "agents" / f"{name}.md").is_file())

    def test_manual_evaluation_cases_are_well_formed(self):
        cases = json.loads((ROOT / "tests/fixtures/companion-evals.json").read_text(encoding="utf-8"))
        self.assertGreaterEqual(len(cases), 3)
        for case in cases:
            self.assertIsInstance(case.get("query"), str)
            self.assertTrue(case.get("expected_behavior"))

if __name__ == "__main__":
    unittest.main()
