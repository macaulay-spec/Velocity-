import assert from 'node:assert/strict';
import { afterEach, test } from 'node:test';
import { createVelocityProxy } from '../src/server.mjs';

const servers = new Set();
afterEach(() => {
  for (const server of servers) server.close();
  servers.clear();
});

async function start(options = {}) {
  const logs = [];
  const server = createVelocityProxy({
    apiKey: 'server-secret',
    rightsConfirmed: true,
    logger: { info: (value) => logs.push(value) },
    ...options,
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  servers.add(server);
  const { port } = server.address();
  return { base: `http://127.0.0.1:${port}`, logs };
}

function jsonResponse(body, status = 200, headers = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json', ...headers },
  });
}

const integratedRoutes = [
  '/api/search?query=Signal%20Zero',
  '/api/trending?page=0&perPage=1',
  '/api/hot-movies-series',
  '/api/item-details?subjectId=123&detailPath=signal-zero',
  '/api/media?subjectId=123&detailPath=signal-zero&season=1&episode=1',
  '/api/v1/moviebox/movies?query=Signal%20Zero&page=1',
];

for (const route of integratedRoutes) {
  test(`allowlists and authenticates ${route.split('?')[0]}`, async () => {
    let capturedKey;
    const { base } = await start({
      fetchImpl: async (_url, init) => {
        capturedKey = init.headers['x-api-key'];
        return jsonResponse({ status: true });
      },
    });

    const response = await fetch(base + route);

    assert.equal(response.status, 200);
    assert.equal(capturedKey, 'server-secret');
  });
}

test('adds the server key and strips client credentials and numeric subjectType', async () => {
  let captured;
  const { base } = await start({
    fetchImpl: async (url, init) => {
      captured = { url: new URL(url), init };
      return jsonResponse({ status: true });
    },
  });

  const response = await fetch(
    `${base}/api/search?query=Signal%20Zero&subjectType=1&apikey=leak`,
  );

  assert.equal(response.status, 200);
  assert.equal(captured.init.headers['x-api-key'], 'server-secret');
  assert.equal(captured.url.searchParams.has('apikey'), false);
  assert.equal(captured.url.searchParams.has('subjectType'), false);
});

test('blocks content routes in production until rights are confirmed', async () => {
  let upstreamCalls = 0;
  const { base } = await start({
    rightsConfirmed: false,
    fetchImpl: async () => {
      upstreamCalls += 1;
      return jsonResponse({ status: true });
    },
  });

  const response = await fetch(`${base}/api/trending`);

  assert.equal(response.status, 451);
  assert.equal(upstreamCalls, 0);
});

test('requires the configured client bearer token', async () => {
  let upstreamCalls = 0;
  const { base } = await start({
    clientToken: 'client-token',
    fetchImpl: async () => {
      upstreamCalls += 1;
      return jsonResponse({ status: true });
    },
  });

  const denied = await fetch(`${base}/api/trending`);
  const allowed = await fetch(`${base}/api/trending`, {
    headers: { authorization: 'Bearer client-token' },
  });

  assert.equal(denied.status, 401);
  assert.equal(allowed.status, 200);
  assert.equal(upstreamCalls, 1);
});

test('blocks unsupported paths and invalid media identifiers', async () => {
  const { base } = await start({ fetchImpl: async () => jsonResponse({}) });

  const unknown = await fetch(`${base}/auth/register`);
  const invalid = await fetch(`${base}/api/media?subjectId=x&detailPath=bad/path`);

  assert.equal(unknown.status, 404);
  assert.equal(invalid.status, 400);
});

test('marks resolver responses private and no-store', async () => {
  const { base } = await start({
    fetchImpl: async () => jsonResponse({ status: true, data: {} }),
  });
  const response = await fetch(
    `${base}/api/media?subjectId=123&detailPath=signal-zero&season=1&episode=1`,
  );

  assert.equal(response.status, 200);
  assert.equal(response.headers.get('cache-control'), 'private, no-store');
});

test('enforces territory and fixed-window rate limits', async () => {
  const { base } = await start({
    allowedTerritories: 'NG,GB',
    rateLimit: 1,
    fetchImpl: async () => jsonResponse({ status: true }),
  });

  const blocked = await fetch(`${base}/api/trending`, {
    headers: { 'x-velocity-territory': 'US' },
  });
  const first = await fetch(`${base}/api/trending`, {
    headers: { 'x-velocity-territory': 'NG' },
  });
  const limited = await fetch(`${base}/api/trending`, {
    headers: { 'x-velocity-territory': 'NG' },
  });

  assert.equal(blocked.status, 451);
  assert.equal(first.status, 200);
  assert.equal(limited.status, 429);
});

test('does not log query strings or secrets', async () => {
  const { base, logs } = await start({
    fetchImpl: async () => jsonResponse({ status: true }),
  });
  await fetch(`${base}/api/search?query=private-title`);

  assert.equal(logs.length, 1);
  assert.equal(logs[0].path, '/api/search');
  assert.equal(JSON.stringify(logs[0]).includes('private-title'), false);
  assert.equal(JSON.stringify(logs[0]).includes('server-secret'), false);
});
