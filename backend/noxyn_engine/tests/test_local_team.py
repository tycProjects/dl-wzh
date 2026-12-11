import importlib.util
from pathlib import Path
from unittest.mock import patch
import sys
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "scripts" / "local_team.py"
spec = importlib.util.spec_from_file_location("local_team", SCRIPT)
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class LocalTeamTests(unittest.TestCase):
    def test_team_has_quality_security_and_primary_roles(self):
        names = [name for name, _ in module.ROLES]
        for role in ("lead", "companion", "planner", "tester", "security", "reviewer", "integrator"):
            self.assertIn(role, names)

    def test_role_names_are_unique(self):
        names = [name for name, _ in module.ROLES]
        self.assertEqual(len(names), len(set(names)))

    def test_primary_roles_use_fable_and_specialists_use_opus(self):
        cfg = module.load_config()
        self.assertEqual(module.resolve_role_model("lead", cfg), cfg["model_profiles"]["fable"]["model_id"])
        self.assertEqual(module.resolve_role_model("companion", cfg), cfg["model_profiles"]["fable"]["model_id"])
        self.assertEqual(module.resolve_role_model("integrator", cfg), cfg["model_profiles"]["fable"]["model_id"])
        self.assertEqual(module.resolve_role_model("roblox_engineer", cfg), cfg["model_profiles"]["opus"]["model_id"])
        self.assertEqual(module.resolve_role_effort("lead", cfg), "high")
        self.assertEqual(module.resolve_role_effort("planner", cfg), "medium")

    def test_model_environment_overrides(self):
        cfg = module.load_config()
        with patch.dict("os.environ", {"NOXYN_FABLE_MODEL": "fable-test", "NOXYN_OPUS_MODEL": "opus-test"}):
            self.assertEqual(module.resolve_role_model("lead", cfg), "fable-test")
            self.assertEqual(module.resolve_role_model("tester", cfg), "opus-test")

    def test_explicit_model_overrides_every_role(self):
        cfg = module.load_config()
        self.assertEqual(module.resolve_role_model("lead", cfg, "local-model"), "local-model")
        self.assertEqual(module.resolve_role_model("builder", cfg, "local-model"), "local-model")

    def test_anthropic_pipeline_routes_fable_opus_then_fable(self):
        seen = []

        def fake_chat(provider, base_url, model, messages, temperature, max_tokens, api_key=None, timeout=180, effort="medium"):
            seen.append((messages[0]["content"], model))
            return "mocked role output"

        report = Path(".noxyn/test-fable-opus-pipeline.md")
        argv = [
            "local_team.py", "--provider", "anthropic", "--roles", "lead,planner,integrator",
            "--task", "test routing", "--output", str(report)
        ]
        try:
            with patch.object(module, "chat", side_effect=fake_chat), patch.object(sys, "argv", argv), patch.dict("os.environ", {"ANTHROPIC_API_KEY": "test-key"}):
                self.assertEqual(module.main(), 0)
            expected = module.load_config()["model_profiles"]
            self.assertEqual([item[1] for item in seen], [
                expected["fable"]["model_id"], expected["opus"]["model_id"], expected["fable"]["model_id"]
            ])
            self.assertTrue(report.exists())
        finally:
            report.unlink(missing_ok=True)
            if report.parent.exists() and not any(report.parent.iterdir()):
                report.parent.rmdir()

    def test_anthropic_messages_request_shape_and_response(self):
        captured = {}

        def fake_post(url, payload, headers=None, timeout=180):
            captured.update({"url": url, "payload": payload, "headers": headers, "timeout": timeout})
            return {"content": [{"type": "text", "text": "hello "}, {"type": "text", "text": "world"}]}

        with patch.object(module, "post", side_effect=fake_post):
            answer = module.chat(
                "anthropic", "https://api.anthropic.com", "fable-model",
                [{"role": "system", "content": "system rules"}, {"role": "user", "content": "hi"}],
                0.2, 512, "secret-test-key", 30
            )

        self.assertEqual(answer, "hello world")
        self.assertEqual(captured["url"], "https://api.anthropic.com/v1/messages")
        self.assertEqual(captured["payload"]["model"], "fable-model")
        self.assertEqual(captured["payload"]["system"], "system rules")
        self.assertEqual(captured["payload"]["messages"], [{"role": "user", "content": "hi"}])
        self.assertEqual(captured["payload"]["output_config"], {"effort": "medium"})
        self.assertNotIn("temperature", captured["payload"])
        self.assertEqual(captured["headers"]["x-api-key"], "secret-test-key")
        self.assertEqual(captured["timeout"], 30)


if __name__ == "__main__":
    unittest.main()
