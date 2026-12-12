import test from 'node:test';
import assert from 'node:assert/strict';
import { createOAuthServer } from './server.js';

test('GET /health returns ok status', async () => {
  const server = createOAuthServer({ clientId: 'cid', clientSecret: 'csec' });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  try {
    const res = await fetch(`http://127.0.0.1:${port}/health`);
    assert.equal(res.status, 200);
    const json = await res.json();
    assert.equal(json.status, 'ok');
    assert.equal(json.configured, true);
  } finally {
    server.close();
  }
});

test('GET / binds to 0.0.0.0 and returns running service status', async () => {
  const server = createOAuthServer({ clientId: 'cid', clientSecret: 'csec' });
  await new Promise((resolve) => server.listen(0, '0.0.0.0', resolve));
  const address = server.address();
  assert.equal(address.address, '0.0.0.0');
  try {
    const res = await fetch(`http://127.0.0.1:${address.port}/`);
    assert.equal(res.status, 200);
    const json = await res.json();
    assert.equal(json.service, 'zipexplorer-oauth-backend');
    assert.equal(json.status, 'running');
    assert.equal(json.health, '/health');
  } finally {
    server.close();
  }
});

test('GET /oauth/github/callback redirects code and state to Android deep link', async () => {
  const server = createOAuthServer({ clientId: 'cid', clientSecret: 'csec' });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  try {
    const res = await fetch(
      `http://127.0.0.1:${port}/oauth/github/callback?code=gh_code_99&state=csrf_state_99`,
      { redirect: 'manual' }
    );
    assert.equal(res.status, 302);
    assert.equal(
      res.headers.get('location'),
      'zipexplorer://oauth/callback?code=gh_code_99&state=csrf_state_99'
    );
  } finally {
    server.close();
  }
});

test('GET /oauth/github/callback rejects missing parameters', async () => {
  const server = createOAuthServer({ clientId: 'cid', clientSecret: 'csec' });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  try {
    const res = await fetch(`http://127.0.0.1:${port}/oauth/github/callback`, {
      redirect: 'manual',
    });
    assert.equal(res.status, 400);
  } finally {
    server.close();
  }
});

test('POST /oauth/github/exchange rejects invalid redirect_uri', async () => {
  const server = createOAuthServer({ clientId: 'cid', clientSecret: 'csec' });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  try {
    const res = await fetch(`http://127.0.0.1:${port}/oauth/github/exchange`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        code: 'code1234',
        state: 'state12345678',
        code_verifier: 'verifier_12345678901234567890123456789012',
        redirect_uri: 'https://evil.example.com/callback',
      }),
    });
    assert.equal(res.status, 400);
  } finally {
    server.close();
  }
});

test('POST /oauth/github/exchange exchanges code and returns profile', async () => {
  const mockFetch = async (url) => {
    if (url.includes('github.com/login/oauth/access_token')) {
      return new Response(
        JSON.stringify({ access_token: 'gho_test_token', token_type: 'bearer', scope: 'repo' }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      );
    }
    if (url.includes('api.github.com/user')) {
      return new Response(
        JSON.stringify({ id: 42, login: 'octocat', name: 'Octo Cat', avatar_url: 'https://example.com/a.png' }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      );
    }
    return new Response('{}', { status: 404 });
  };

  const server = createOAuthServer({
    clientId: 'cid',
    clientSecret: 'csec',
    fetchImpl: mockFetch,
  });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  try {
    const res = await fetch(`http://127.0.0.1:${port}/oauth/github/exchange`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        code: 'valid_code_123',
        state: 'valid_state_1234',
        code_verifier: 'verifier_12345678901234567890123456789012',
        redirect_uri: 'zipexplorer://oauth/callback',
      }),
    });
    assert.equal(res.status, 200);
    const json = await res.json();
    assert.equal(json.access_token, 'gho_test_token');
    assert.equal(json.user.login, 'octocat');
  } finally {
    server.close();
  }
});

test('POST /oauth/github/revoke calls GitHub application token deletion endpoint', async () => {
  let calledMethod = '';
  let calledUrl = '';
  const mockFetch = async (url, init) => {
    calledUrl = url;
    calledMethod = init.method;
    return new Response(null, { status: 204 });
  };

  const server = createOAuthServer({
    clientId: 'cid_123',
    clientSecret: 'csec_456',
    fetchImpl: mockFetch,
  });
  await new Promise((resolve) => server.listen(0, resolve));
  const { port } = server.address();
  try {
    const res = await fetch(`http://127.0.0.1:${port}/oauth/github/revoke`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ access_token: 'gho_revoke_me_123' }),
    });
    assert.equal(res.status, 200);
    assert.equal(calledMethod, 'DELETE');
    assert.equal(calledUrl, 'https://api.github.com/applications/cid_123/token');
  } finally {
    server.close();
  }
});
