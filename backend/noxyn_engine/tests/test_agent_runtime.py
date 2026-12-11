import importlib.util
from pathlib import Path
from unittest.mock import patch
import tempfile, unittest

SCRIPT = Path(__file__).resolve().parents[1] / "scripts" / "agent_runtime.py"
spec = importlib.util.spec_from_file_location("agent_runtime", SCRIPT)
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)

class AgentRuntimeTests(unittest.TestCase):
    def test_memory_recall_is_persistent_and_relevant(self):
        with tempfile.TemporaryDirectory() as d:
            old = module.DB
            module.DB = Path(d) / "memory.sqlite3"
            try:
                module.remember("t1", "Roblox inventory", "Designed inventory slots and persistence")
                self.assertEqual(module.recall("Roblox inventory")[0]["task"], "Roblox inventory")
            finally: module.DB = old

    def test_safe_run_rejects_unlisted_commands_without_execution(self):
        with patch.object(module.subprocess, "run") as run:
            result = module.safe_run("rm -rf .")
            self.assertFalse(result["ok"])
            run.assert_not_called()

    def test_safe_run_executes_exact_allowlisted_argv_without_shell(self):
        fake = type("P", (), {"returncode":0,"stdout":"ok","stderr":""})()
        with patch.object(module.subprocess, "run", return_value=fake) as run:
            result = module.safe_run("git status --short")
            self.assertTrue(result["ok"])
            self.assertFalse(run.call_args.kwargs["shell"])

    def test_patch_requires_approval(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/"x.patch"; p.write_text("diff --git a/a b/a\n")
            with patch.object(module, "ROOT", Path(d)):
                result=module.apply_patch(p, False)
                self.assertFalse(result["ok"])
                self.assertIn("approve-write", result["error"])

    def test_runtime_runs_fable_then_parallel_specialists_then_fable(self):
        calls=[]
        def fake_ask(provider, base, model, key, role, task, context, effort="medium", timeout=240):
            calls.append((role, model))
            return f"output-{role}"
        with tempfile.TemporaryDirectory() as d:
            old_db=module.DB
            module.DB=Path(d)/"runtime.sqlite3"
            try:
                with patch.object(module, "ask", side_effect=fake_ask), patch.object(module, "workspace_context", return_value="workspace"):
                    result=module.run_task("test task", provider="anthropic", base="https://api.anthropic.com", api_key="test", specialists=["architect","tester"], output=str(Path(d)/"report.md"))
                self.assertEqual(result["specialists_completed"],2)
                self.assertEqual(calls[0][0],"lead")
                self.assertEqual(calls[-1][0],"integrator")
                self.assertEqual({x[0] for x in calls[1:-1]},{"architect","tester"})
            finally: module.DB=old_db

if __name__ == "__main__": unittest.main()
