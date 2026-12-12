import http from 'node:http';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const MAX_BODY_BYTES = 16 * 1024;
const RATE_LIMIT_WINDOW_MS = 60_000;
const RATE_LIMIT_MAX_REQUESTS = 30;
const UPSTREAM_TIMEOUT_MS = 15_000;

export function createOAuthServer({
  clientId = process.env.GITHUB_CLIENT_ID || '',
  clientSecret = process.env.GITHUB_CLIENT_SECRET || '',
  allowedRedirectUri = process.env.ALLOWED_REDIRECT_URI || 'zipexplorer://oauth/callback',
  fetchImpl = globalThis.fetch,
} = {}) {
  const rateBuckets = new Map();
  const allowedRedirectSet = new Set(
    allowedRedirectUri
      .split(',')
      .map((item) => item.trim())
      .filter(Boolean)
  );
  const primaryAppRedirectUri =
    [...allowedRedirectSet].find((uri) => uri.startsWith('zipexplorer://')) ||
    'zipexplorer://oauth/callback';

  function extractClientIp(req) {
    const forwarded = req.headers['x-forwarded-for'];
    if (typeof forwarded === 'string' && forwarded.trim()) {
      return forwarded.split(',')[0].trim();
    }
    return req.socket?.remoteAddress || 'unknown';
  }

  function isRateLimited(ip) {
    const now = Date.now();
    if (rateBuckets.size > 2000) {
      for (const [key, timestamps] of rateBuckets.entries()) {
        if (timestamps.every((ts) => now - ts >= RATE_LIMIT_WINDOW_MS)) {
          rateBuckets.delete(key);
        }
      }
    }
    const bucket = rateBuckets.get(ip) || [];
    const recent = bucket.filter((ts) => now - ts < RATE_LIMIT_WINDOW_MS);
    if (recent.length >= RATE_LIMIT_MAX_REQUESTS) {
      rateBuckets.set(ip, recent);
      return true;
    }
    recent.push(now);
    rateBuckets.set(ip, recent);
    return false;
  }

  function sendJson(res, statusCode, payload) {
    const body = JSON.stringify(payload);
    res.writeHead(statusCode, {
      'Content-Type': 'application/json; charset=utf-8',
      'Cache-Control': 'no-store',
      'Pragma': 'no-cache',
      'X-Content-Type-Options': 'nosniff',
      'X-Frame-Options': 'DENY',
    });
    res.end(body);
  }

  function sendRedirect(res, location) {
    res.writeHead(302, {
      Location: location,
      'Cache-Control': 'no-store',
      'Pragma': 'no-cache',
      'X-Content-Type-Options': 'nosniff',
      'X-Frame-Options': 'DENY',
    });
    res.end();
  }

  function readJsonBody(req) {
    return new Promise((resolve, reject) => {
      let size = 0;
      const chunks = [];
      req.on('data', (chunk) => {
        size += chunk.length;
        if (size > MAX_BODY_BYTES) {
          reject(new Error('PAYLOAD_TOO_LARGE'));
          req.destroy();
          return;
        }
        chunks.push(chunk);
      });
      req.on('end', () => {
        try {
          const text = Buffer.concat(chunks).toString('utf8');
          resolve(text ? JSON.parse(text) : {});
        } catch {
          reject(new Error('INVALID_JSON'));
        }
      });
      req.on('error', reject);
    });
  }

  return http.createServer(async (req, res) => {
    const url = new URL(req.url || '/', 'http://localhost');

    if (req.method === 'GET' && url.pathname === '/health') {
      return sendJson(res, 200, {
        status: 'ok',
        configured: Boolean(clientId && clientSecret),
      });
    }

    const clientIp = extractClientIp(req);
    if (isRateLimited(clientIp)) {
      return sendJson(res, 429, { error: 'rate_limited', message: 'Too many requests.' });
    }

    if (req.method === 'GET' && url.pathname === '/') {
      return sendJson(res, 200, {
        service: 'zipexplorer-oauth-backend',
        status: 'running',
        health: '/health',
      });
    }

    if (req.method === 'GET' && url.pathname === '/oauth/github/callback') {
      const target = new URL(primaryAppRedirectUri);
      const code = url.searchParams.get('code');
      const state = url.searchParams.get('state');
      const error = url.searchParams.get('error');
      const errorDescription = url.searchParams.get('error_description');

      if (error) {
        target.searchParams.set('error', error);
        if (errorDescription) {
          target.searchParams.set('error_description', errorDescription);
        }
        return sendRedirect(res, target.toString());
      }

      if (!code || !state) {
        return sendJson(res, 400, {
          error: 'invalid_callback',
          message: 'Missing required OAuth callback query parameters (code, state).',
        });
      }

      target.searchParams.set('code', code);
      target.searchParams.set('state', state);
      return sendRedirect(res, target.toString());
    }

    if (req.method === 'POST' && url.pathname === '/oauth/github/exchange') {
      if (!clientId || !clientSecret) {
        return sendJson(res, 500, {
          error: 'server_not_configured',
          message: 'Server OAuth credentials are not configured.',
        });
      }

      let body;
      try {
        body = await readJsonBody(req);
      } catch (err) {
        const code = err.message === 'PAYLOAD_TOO_LARGE' ? 413 : 400;
        return sendJson(res, code, { error: 'invalid_request', message: 'Invalid JSON payload.' });
      }

      const { code, state, code_verifier: codeVerifier, redirect_uri: redirectUri } = body || {};

      if (
        typeof code !== 'string' ||
        code.length < 4 ||
        typeof state !== 'string' ||
        state.length < 8 ||
        typeof codeVerifier !== 'string' ||
        codeVerifier.length < 32 ||
        typeof redirectUri !== 'string' ||
        !allowedRedirectSet.has(redirectUri)
      ) {
        return sendJson(res, 400, {
          error: 'invalid_request',
          message: 'Missing or invalid OAuth exchange parameters.',
        });
      }

      try {
        const tokenResponse = await fetchImpl('https://github.com/login/oauth/access_token', {
          method: 'POST',
          headers: {
            Accept: 'application/json',
            'Content-Type': 'application/json',
            'User-Agent': 'ZipExplorer-OAuth-Backend/1.0',
          },
          body: JSON.stringify({
            client_id: clientId,
            client_secret: clientSecret,
            code,
            redirect_uri: redirectUri,
            code_verifier: codeVerifier,
          }),
          signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
        });

        const tokenData = await tokenResponse.json();
        if (!tokenResponse.ok || tokenData.error || !tokenData.access_token) {
          return sendJson(res, 401, {
            error: tokenData.error || 'token_exchange_failed',
            message: tokenData.error_description || 'GitHub rejected the authorization code.',
          });
        }

        const userResponse = await fetchImpl('https://api.github.com/user', {
          headers: {
            Accept: 'application/vnd.github+json',
            Authorization: `Bearer ${tokenData.access_token}`,
            'User-Agent': 'ZipExplorer-OAuth-Backend/1.0',
          },
          signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
        });

        if (!userResponse.ok) {
          return sendJson(res, 502, {
            error: 'profile_fetch_failed',
            message: 'Unable to verify GitHub user profile.',
          });
        }

        const user = await userResponse.json();
        return sendJson(res, 200, {
          access_token: tokenData.access_token,
          token_type: tokenData.token_type || 'bearer',
          scope: tokenData.scope || '',
          expires_in: tokenData.expires_in ?? null,
          user: {
            id: user.id,
            login: user.login,
            name: user.name ?? null,
            avatar_url: user.avatar_url || '',
            html_url: user.html_url || '',
            email: user.email ?? null,
          },
        });
      } catch {
        return sendJson(res, 502, {
          error: 'upstream_error',
          message: 'Failed to communicate with GitHub OAuth endpoints.',
        });
      }
    }

    if (req.method === 'POST' && url.pathname === '/oauth/github/revoke') {
      if (!clientId || !clientSecret) {
        return sendJson(res, 500, {
          error: 'server_not_configured',
          message: 'Server OAuth credentials are not configured.',
        });
      }

      let body;
      try {
        body = await readJsonBody(req);
      } catch {
        return sendJson(res, 400, { error: 'invalid_request', message: 'Invalid JSON payload.' });
      }

      const accessToken = body?.access_token;
      if (typeof accessToken !== 'string' || accessToken.length < 8) {
        return sendJson(res, 400, { error: 'invalid_request', message: 'Missing access_token.' });
      }

      try {
        const basicAuth = Buffer.from(`${clientId}:${clientSecret}`).toString('base64');
        const revokeRes = await fetchImpl(
          `https://api.github.com/applications/${encodeURIComponent(clientId)}/token`,
          {
            method: 'DELETE',
            headers: {
              Accept: 'application/vnd.github+json',
              Authorization: `Basic ${basicAuth}`,
              'Content-Type': 'application/json',
              'User-Agent': 'ZipExplorer-OAuth-Backend/1.0',
            },
            body: JSON.stringify({ access_token: accessToken }),
            signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
          }
        );
        if (!revokeRes.ok && revokeRes.status !== 404) {
          return sendJson(res, 502, { error: 'revoke_failed', message: 'GitHub token revocation failed.' });
        }
        return sendJson(res, 200, { revoked: true });
      } catch {
        return sendJson(res, 502, { error: 'upstream_error', message: 'Failed to revoke token.' });
      }
    }

    return sendJson(res, 404, { error: 'not_found', message: 'Route not found.' });
  });
}

const isEntrypoint =
  Boolean(process.argv[1]) &&
  import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href;

if (isEntrypoint) {
  const port = Number(process.env.PORT || 8080);
  const host = process.env.HOST || '0.0.0.0';
  const server = createOAuthServer();

  server.listen(port, host, () => {
    console.log(`ZipExplorer OAuth backend listening on http://${host}:${port}`);
  });

  const shutdown = () => {
    server.close(() => {
      process.exit(0);
    });
  };
  process.on('SIGTERM', shutdown);
  process.on('SIGINT', shutdown);
}
