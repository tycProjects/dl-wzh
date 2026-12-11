import json
import os
import tempfile
import unittest
from unittest.mock import patch

from fastapi.testclient import TestClient

import main


class FakeResponse:
    def __init__(self, payload):
        self.payload = payload

    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False

    def read(self):
        return json.dumps(self.payload).encode()


class NoxynApiTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.NamedTemporaryFile(delete=False)
        self.tmp.close()
        main.DB_PATH = main.Path(self.tmp.name)
        self.client = TestClient(main.app)

    def tearDown(self):
        os.unlink(self.tmp.name)

    def test_health_exposes_integrated_runtime(self):
        response = self.client.get('/health')
        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertIn('FABLE', body['agents'])
        self.assertTrue(body['runtime']['multi_agent_orchestration'])
        self.assertIn('security', body['runtime']['specialists'])

    def test_agents_endpoint_lists_personas_and_specialists(self):
        response = self.client.get('/v1/agents')
        self.assertEqual(response.status_code, 200)
        self.assertEqual({x['id'] for x in response.json()['agents']}, {'FABLE', 'SOL', 'ASTRA', 'NEON', 'ARGON'})

    def test_reject_unknown_agent(self):
        response = self.client.post('/v1/chat', json={'message': 'hello', 'agent': 'UNKNOWN'})
        self.assertEqual(response.status_code, 400)

    @patch.dict(os.environ, {
        'NOXYN_PROVIDER': 'openai_compatible',
        'NOXYN_BASE_URL': 'https://example.invalid/v1',
        'NOXYN_MODEL': 'test-model',
        'NOXYN_API_KEY': 'test-key',
    })
    @patch('main.urlopen')
    def test_chat_response_and_history(self, mocked_urlopen):
        mocked_urlopen.return_value = FakeResponse({'choices': [{'message': {'content': 'Hello from FABLE'}}]})
        response = self.client.post('/v1/chat', json={'message': 'Hello', 'agent': 'FABLE', 'model': 'default'})
        self.assertEqual(response.status_code, 200, response.text)
        data = response.json()
        self.assertEqual(data['reply'], 'Hello from FABLE')
        history = self.client.get('/v1/history/' + data['conversation_id'])
        self.assertEqual(len(history.json()['messages']), 2)
        payload = json.loads(mocked_urlopen.call_args.args[0].data.decode())
        self.assertIn('NØXYN Companion', payload['messages'][0]['content'])

    @patch.dict(os.environ, {
        'NOXYN_PROVIDER': 'openai_compatible',
        'NOXYN_BASE_URL': 'http://127.0.0.1:1234/v1',
        'NOXYN_FABLE_MODEL': 'fable-model',
        'NOXYN_OPUS_MODEL': 'opus-model',
    })
    @patch('main.urlopen')
    def test_specialist_personas_route_to_opus_profile(self, mocked_urlopen):
        mocked_urlopen.return_value = FakeResponse({'choices': [{'message': {'content': 'NEON reply'}}]})
        response = self.client.post('/v1/chat', json={'message': 'Review this design', 'agent': 'NEON'})
        self.assertEqual(response.status_code, 200, response.text)
        payload = json.loads(mocked_urlopen.call_args.args[0].data.decode())
        self.assertEqual(payload['model'], 'opus-model')

    @patch.dict(os.environ, {
        'NOXYN_PROVIDER': 'ollama',
        'NOXYN_BASE_URL': 'http://127.0.0.1:11434',
        'NOXYN_MODEL': 'qwen-local',
    })
    @patch('main.urlopen')
    def test_native_ollama_chat(self, mocked_urlopen):
        mocked_urlopen.return_value = FakeResponse({'message': {'content': 'Local model reply'}})
        response = self.client.post('/v1/chat', json={'message': 'Hi', 'agent': 'NEON'})
        self.assertEqual(response.status_code, 200, response.text)
        self.assertEqual(response.json()['reply'], 'Local model reply')
        self.assertTrue(mocked_urlopen.call_args.args[0].full_url.endswith('/api/chat'))

    @patch.dict(os.environ, {
        'NOXYN_PROVIDER': 'anthropic',
        'NOXYN_BASE_URL': 'https://api.anthropic.com/v1',
        'NOXYN_API_KEY': 'test-key',
    })
    def test_anthropic_runtime_base_is_normalized(self):
        provider, base, key, timeout, model = main.runtime_provider_config('default')
        self.assertEqual(provider, 'anthropic')
        self.assertEqual(base, 'https://api.anthropic.com')
        self.assertEqual(key, 'test-key')
        self.assertIsNone(model)

    @patch.dict(os.environ, {
        'NOXYN_PROVIDER': 'openai_compatible',
        'NOXYN_BASE_URL': 'https://api.example.com/v1',
        'NOXYN_API_KEY': 'server-key',
        'NOXYN_MODEL': 'chosen-model',
    })
    @patch.object(main.agent_runtime, 'run_task')
    def test_team_route_runs_integrated_runtime_and_saves_history(self, mocked_run_task):
        mocked_run_task.return_value = {
            'reply': 'FABLE integrated the specialist reports.',
            'task_id': 'abc123def456',
            'specialists_completed': 6,
            'specialists_failed': {},
            'duration': 14.2,
            'provider': 'openai-compatible',
            'fable_model': 'chosen-model',
            'opus_model': 'chosen-model',
        }
        response = self.client.post('/v1/agent/run', json={'message': 'Build a secure notes app'})
        self.assertEqual(response.status_code, 200, response.text)
        data = response.json()
        self.assertEqual(data['reply'], 'FABLE integrated the specialist reports.')
        self.assertEqual(data['specialists_completed'], 6)
        self.assertEqual(mocked_run_task.call_args.kwargs['provider'], 'openai-compatible')
        self.assertEqual(mocked_run_task.call_args.kwargs['model'], 'chosen-model')
        history = self.client.get('/v1/history/' + data['conversation_id']).json()['messages']
        self.assertEqual(len(history), 2)
        self.assertEqual(history[-1]['content'], data['reply'])

    def test_team_route_rejects_invalid_specialist(self):
        response = self.client.post('/v1/agent/run', json={
            'message': 'do a thing',
            'specialists': ['root_shell_executor'],
        })
        self.assertEqual(response.status_code, 400)

    @patch.dict(os.environ, {
        'NOXYN_PROVIDER': 'openai_compatible',
        'NOXYN_BASE_URL': 'https://api.example.com/v1',
    }, clear=True)
    def test_team_route_blocks_remote_compatible_without_key(self):
        response = self.client.post('/v1/agent/run', json={'message': 'run team'})
        self.assertEqual(response.status_code, 503)


if __name__ == '__main__':
    unittest.main()
