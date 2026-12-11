"""End-to-end orchestration test against a local mock OpenAI-compatible model server."""
import json
import tempfile
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from unittest.mock import patch

from fastapi.testclient import TestClient

import main
from noxyn_engine.scripts import agent_runtime


class MockModelHandler(BaseHTTPRequestHandler):
    requests_seen = []
    lock = threading.Lock()

    def do_POST(self):
        length = int(self.headers.get("Content-Length", "0"))
        payload = json.loads(self.rfile.read(length).decode("utf-8"))
        messages = payload.get("messages", [])
        user_message = messages[-1].get("content", "") if messages else ""
        role = "unknown"
        if user_message.startswith("ROLE: "):
            role = user_message.splitlines()[0].replace("ROLE: ", "", 1).strip()
        with self.lock:
            self.requests_seen.append(role)
        response = {
            "choices": [{"message": {"content": f"Mock verified output from {role}."}}]
        }
        data = json.dumps(response).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, *_args):
        return


class AgentRuntimeIntegrationTests(unittest.TestCase):
    def test_fable_parallel_specialists_and_integrator_pipeline(self):
        MockModelHandler.requests_seen = []
        server = ThreadingHTTPServer(("127.0.0.1", 0), MockModelHandler)
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            with tempfile.TemporaryDirectory() as tmp:
                temp_root = Path(tmp)
                with patch.object(agent_runtime, "DB", temp_root / "runtime.sqlite3"):
                    result = agent_runtime.run_task(
                        task="Exercise the NØXYN runtime integration path",
                        provider="openai-compatible",
                        base=f"http://127.0.0.1:{server.server_port}/v1",
                        model="mock-model",
                        specialists=agent_runtime.DEFAULT_SPECIALISTS,
                        max_workers=4,
                        timeout=15,
                        output=str(temp_root / "runtime-report.md"),
                    )
                    self.assertEqual(result["specialists_completed"], 6)
                    self.assertEqual(result["specialists_failed"], {})
                    self.assertIn("integrator", result["reply"])
                    self.assertTrue((temp_root / "runtime-report.md").is_file())
                    self.assertEqual(len(MockModelHandler.requests_seen), 8)
                    self.assertEqual(MockModelHandler.requests_seen.count("lead"), 1)
                    self.assertEqual(MockModelHandler.requests_seen.count("integrator"), 1)
                    for role in agent_runtime.DEFAULT_SPECIALISTS:
                        self.assertEqual(MockModelHandler.requests_seen.count(role), 1)
                    remembered = agent_runtime.recall("NØXYN runtime integration path", 5)
                    self.assertTrue(remembered)
                    self.assertIn("Exercise the NØXYN runtime integration path", remembered[0]["task"])
        finally:
            server.shutdown()
            server.server_close()
            thread.join(timeout=2)


    def test_android_api_team_endpoint_executes_real_runtime_path(self):
        MockModelHandler.requests_seen = []
        server = ThreadingHTTPServer(("127.0.0.1", 0), MockModelHandler)
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        old_db_path = main.DB_PATH
        try:
            with tempfile.TemporaryDirectory() as tmp:
                temp_root = Path(tmp)
                main.DB_PATH = temp_root / "chat.sqlite3"
                original_run_task = agent_runtime.run_task

                def run_with_temp_report(**kwargs):
                    kwargs["output"] = str(temp_root / "api-team-report.md")
                    return original_run_task(**kwargs)

                with patch.object(agent_runtime, "DB", temp_root / "runtime.sqlite3"), \
                     patch.object(main.agent_runtime, "run_task", side_effect=run_with_temp_report), \
                     patch.dict("os.environ", {
                         "NOXYN_PROVIDER": "openai_compatible",
                         "NOXYN_BASE_URL": f"http://127.0.0.1:{server.server_port}/v1",
                         "NOXYN_MODEL": "mock-model",
                         "NOXYN_TIMEOUT": "15",
                         "NOXYN_MAX_WORKERS": "4",
                     }):
                    client = TestClient(main.app)
                    response = client.post("/v1/agent/run", json={"message": "Run the real backend agent route"})
                    self.assertEqual(response.status_code, 200, response.text)
                    data = response.json()
                    self.assertEqual(data["specialists_completed"], 6)
                    self.assertIn("integrator", data["reply"])
                    self.assertEqual(len(MockModelHandler.requests_seen), 8)
                    task_response = client.get(f"/v1/agent/tasks/{data['task_id']}")
                    self.assertEqual(task_response.status_code, 200, task_response.text)
                    self.assertEqual(task_response.json()["status"], "completed")
                    history = client.get(f"/v1/history/{data['conversation_id']}").json()["messages"]
                    self.assertEqual(len(history), 2)
                    self.assertTrue((temp_root / "api-team-report.md").is_file())
        finally:
            main.DB_PATH = old_db_path
            server.shutdown()
            server.server_close()
            thread.join(timeout=2)


if __name__ == "__main__":
    unittest.main()
