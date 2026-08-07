import { createHash, randomUUID, timingSafeEqual } from 'node:crypto';
import { createServer } from 'node:http';

const DEFAULT_UPSTREAM = 'https://api.zstlab.cyou';
const DEFAULT_MAX_RESPONSE_BYTES = 6 * 1024 * 1024;
const DEFAULT_TIMEOUT_MS = 25_000;
const ALLOWED_PATHS = new Set([
  '/api/search',
  '/api/trending',
  '/api/hot-movies-series',
  '/api/item-details',
  '/api/media',
  '/api/v1/moviebox/movies',
]);

export function createVelocityProxy(options = {}) {
  const config = {
    apiKey: options.apiKey ?? process.env.ZST_API_KEY ?? '',
    clientToken: options.clientToken ?? process.env.VELOCITY_CLIENT_TOKEN ?? '',
    allowedTerritories: parseSet(
      options.allowedTerritories ?? process.env.ALLOWED_TERRITORIES ?? '',
    ),
    allowedOrigins: parseSet(options.allowedOrigins ?? process.env.ALLOWED_ORIGINS ?? ''),
    rightsConfirmed:
      options.rightsConfirmed ??
      (process.env.CONTENT_RIGHTS_CONFIRMED === 'true' ||
        process.env.NODE_ENV !== 'production'),
    upstreamBase: options.upstreamBase ?? process.env.ZST_BASE_URL ?? DEFAULT_UPSTREAM,
    timeoutMs: positiveInteger(options.timeoutMs ?? process.env.UPSTREAM_TIMEOUT_MS, DEFAULT_TIMEOUT_MS),
    maxResponseBytes: positiveInteger(
      options.maxResponseBytes ?? process.env.MAX_RESPONSE_BYTES,
      DEFAULT_MAX_RESPONSE_BYTES,
    ),
    rateLimit: positiveInteger(options.rateLimit ?? process.env.RATE_LIMIT_PER_MINUTE, 120),
    trustProxy: options.trustProxy ?? process.env.TRUST_PROXY === 'true',
    fetchImpl: options.fetchImpl ?? globalThis.fetch,
    logger: options.logger ?? console,
    now: options.now ?? Date.now,
  };
  const limiter = createRateLimiter(config.rateLimit, config.now);

  return createServer(async (request, response) => {
    const requestId = randomUUID();
    const startedAt = config.now();
    applySecurityHeaders(response, requestId);

    try {
      const requestUrl = new URL(request.url ?? '/', 'http://velocity.local');

      if (requestUrl.pathname === '/health') {
        return sendJson(response, 200, { status: 'ok', service: 'velocity-gateway' });
      }

      if (requestUrl.pathname === '/ready') {
        return handleReadiness(config, response);
      }

      if (request.method === 'OPTIONS') {
        return handlePreflight(request, response, config.allowedOrigins);
      }

      if (request.method !== 'GET' || !ALLOWED_PATHS.has(requestUrl.pathname)) {
        return sendJson(response, 404, { error: 'Not found', requestId });
      }

      if (!config.rightsConfirmed) {
        return sendJson(response, 451, {
          error: 'Content proxying is disabled until distribution rights are confirmed',
          requestId,
        });
      }

      if (!authorizeClient(request, config.clientToken)) {
        return sendJson(response, 401, { error: 'Unauthorized', requestId });
      }

      if (!allowTerritory(request, config.allowedTerritories)) {
        return sendJson(response, 451, {
          error: 'Content is unavailable in this territory',
          requestId,
        });
      }

      const clientId = clientFingerprint(request, config.trustProxy);
      if (!limiter.allow(clientId)) {
        response.setHeader('retry-after', '60');
        return sendJson(response, 429, { error: 'Rate limit exceeded', requestId });
      }

      if (!config.apiKey) {
        return sendJson(response, 503, {
          error: 'Upstream credential is not configured',
          requestId,
        });
      }

      const validationError = validateQuery(requestUrl);
      if (validationError) {
        return sendJson(response, 400, { error: validationError, requestId });
      }

      const upstreamUrl = buildUpstreamUrl(config.upstreamBase, requestUrl);
      const upstreamResponse = await config.fetchImpl(upstreamUrl, {
        method: 'GET',
        redirect: 'manual',
        headers: {
          accept: 'application/json',
          'x-api-key': config.apiKey,
          'user-agent': 'velocity-gateway/1.0',
          'x-request-id': requestId,
        },
        signal: AbortSignal.timeout(config.timeoutMs),
      });

      if (upstreamResponse.status >= 300 && upstreamResponse.status < 400) {
        return sendJson(response, 502, { error: 'Unexpected upstream redirect', requestId });
      }

      const declaredLength = Number(upstreamResponse.headers.get('content-length') ?? 0);
      if (declaredLength > config.maxResponseBytes) {
        return sendJson(response, 502, { error: 'Upstream response is too large', requestId });
      }

      const body = Buffer.from(await upstreamResponse.arrayBuffer());
      if (body.byteLength > config.maxResponseBytes) {
        return sendJson(response, 502, { error: 'Upstream response is too large', requestId });
      }

      applyCors(request, response, config.allowedOrigins);
      response.statusCode = normalizeUpstreamStatus(upstreamResponse.status);
      response.setHeader('content-type', safeContentType(upstreamResponse.headers.get('content-type')));
      response.setHeader(
        'cache-control',
        requestUrl.pathname === '/api/media' ? 'private, no-store' : 'private, max-age=30',
      );
      response.end(body);
    } catch (error) {
      const status = error?.name === 'TimeoutError' ? 504 : 502;
      sendJson(response, status, {
        error: status === 504 ? 'Upstream timeout' : 'Upstream unavailable',
        requestId,
      });
    } finally {
      config.logger.info?.({
        requestId,
        method: request.method,
        path: safePath(request.url),
        status: response.statusCode,
        durationMs: Math.max(0, config.now() - startedAt),
      });
    }
  });
}

async function handleReadiness(config, response) {
  if (!config.apiKey) return sendJson(response, 503, { status: 'not-ready' });
  try {
    const url = new URL('/api/trending', config.upstreamBase);
    url.searchParams.set('page', '0');
    url.searchParams.set('perPage', '1');
    const upstream = await config.fetchImpl(url, {
      method: 'GET',
      redirect: 'manual',
      headers: { 'x-api-key': config.apiKey, accept: 'application/json' },
      signal: AbortSignal.timeout(Math.min(config.timeoutMs, 8_000)),
    });
    return sendJson(response, upstream.ok ? 200 : 503, {
      status: upstream.ok ? 'ready' : 'not-ready',
    });
  } catch {
    return sendJson(response, 503, { status: 'not-ready' });
  }
}

function validateQuery(url) {
  const pageError = validateInteger(url.searchParams.get('page'), 'page', 0, 10_000);
  if (pageError) return pageError;
  const perPageError = validateInteger(url.searchParams.get('perPage'), 'perPage', 1, 50);
  if (perPageError) return perPageError;

  if (url.pathname === '/api/search') {
    const query = url.searchParams.get('query')?.trim() ?? '';
    if (query.length < 2 || query.length > 200) return 'query must contain 2 to 200 characters';
    // Numeric subjectType changes the upstream to non-resolvable TMDB records.
    url.searchParams.delete('subjectType');
  }

  if (url.pathname === '/api/v1/moviebox/movies') {
    const query = url.searchParams.get('query');
    if (query != null && query.trim().length > 200) return 'query is too long';
    url.searchParams.delete('search');
  }

  if (url.pathname === '/api/item-details' || url.pathname === '/api/media') {
    const subjectId = url.searchParams.get('subjectId')?.trim() ?? '';
    if (!/^[A-Za-z0-9_-]{1,96}$/.test(subjectId)) return 'invalid subjectId';
    const optionalDetailPath = url.searchParams.get('detailPath');
    if (
      optionalDetailPath != null &&
      !/^[A-Za-z0-9_-]{1,240}$/.test(optionalDetailPath.trim())
    ) {
      return 'invalid detailPath';
    }
  }

  if (url.pathname === '/api/media') {
    const detailPath = url.searchParams.get('detailPath')?.trim() ?? '';
    if (!/^[A-Za-z0-9_-]{1,240}$/.test(detailPath)) return 'invalid detailPath';
    const seasonError = validateInteger(url.searchParams.get('season'), 'season', 0, 10_000);
    if (seasonError) return seasonError;
    const episodeError = validateInteger(url.searchParams.get('episode'), 'episode', 0, 100_000);
    if (episodeError) return episodeError;
  }

  url.searchParams.delete('apikey');
  return null;
}

function buildUpstreamUrl(base, incoming) {
  const upstream = new URL(incoming.pathname, base);
  for (const [key, value] of incoming.searchParams) {
    if (key.toLowerCase() !== 'apikey') upstream.searchParams.append(key, value);
  }
  return upstream;
}

function validateInteger(value, name, min, max) {
  if (value == null) return null;
  if (!/^\d+$/.test(value)) return `${name} must be an integer`;
  const number = Number(value);
  return number < min || number > max ? `${name} is outside the allowed range` : null;
}

function authorizeClient(request, configuredToken) {
  if (!configuredToken) return true;
  const provided = request.headers.authorization?.replace(/^Bearer\s+/i, '') ?? '';
  const expectedHash = createHash('sha256').update(configuredToken).digest();
  const providedHash = createHash('sha256').update(provided).digest();
  return timingSafeEqual(expectedHash, providedHash);
}

function allowTerritory(request, allowedTerritories) {
  if (allowedTerritories.size === 0) return true;
  const territory = String(request.headers['x-velocity-territory'] ?? '').toUpperCase();
  return allowedTerritories.has(territory);
}

function createRateLimiter(maxRequests, now) {
  const clients = new Map();
  return {
    allow(client) {
      const minute = Math.floor(now() / 60_000);
      const current = clients.get(client);
      if (!current || current.minute !== minute) {
        clients.set(client, { minute, count: 1 });
        if (clients.size > 10_000) clients.clear();
        return true;
      }
      current.count += 1;
      return current.count <= maxRequests;
    },
  };
}

function clientFingerprint(request, trustProxy) {
  if (trustProxy) {
    const forwarded = String(request.headers['x-forwarded-for'] ?? '').split(',')[0].trim();
    if (forwarded) return forwarded;
  }
  return request.socket.remoteAddress || 'unknown';
}

function applySecurityHeaders(response, requestId) {
  response.setHeader('x-content-type-options', 'nosniff');
  response.setHeader('referrer-policy', 'no-referrer');
  response.setHeader('x-frame-options', 'DENY');
  response.setHeader('permissions-policy', 'camera=(), microphone=(), geolocation=()');
  response.setHeader('content-security-policy', "default-src 'none'; frame-ancestors 'none'");
  response.setHeader('x-request-id', requestId);
}

function applyCors(request, response, allowedOrigins) {
  const origin = request.headers.origin;
  if (origin && allowedOrigins.has(origin)) {
    response.setHeader('access-control-allow-origin', origin);
    response.setHeader('vary', 'origin');
  }
}

function handlePreflight(request, response, allowedOrigins) {
  const origin = request.headers.origin;
  if (!origin || !allowedOrigins.has(origin)) return sendJson(response, 403, { error: 'Forbidden' });
  response.statusCode = 204;
  response.setHeader('access-control-allow-origin', origin);
  response.setHeader('access-control-allow-methods', 'GET, OPTIONS');
  response.setHeader(
    'access-control-allow-headers',
    'authorization, content-type, x-velocity-territory',
  );
  response.setHeader('access-control-max-age', '600');
  response.end();
}

function sendJson(response, status, value) {
  if (response.writableEnded) return;
  const body = JSON.stringify(value);
  response.statusCode = status;
  response.setHeader('content-type', 'application/json; charset=utf-8');
  response.setHeader('cache-control', 'no-store');
  response.end(body);
}

function normalizeUpstreamStatus(status) {
  return status >= 100 && status <= 599 ? status : 502;
}

function safeContentType(value) {
  return value?.toLowerCase().startsWith('application/json')
    ? 'application/json; charset=utf-8'
    : 'application/octet-stream';
}

function safePath(rawUrl) {
  try {
    return new URL(rawUrl ?? '/', 'http://velocity.local').pathname;
  } catch {
    return '/';
  }
}

function parseSet(value) {
  return new Set(
    String(value)
      .split(',')
      .map((entry) => entry.trim())
      .filter(Boolean)
      .map((entry) => (entry.length === 2 ? entry.toUpperCase() : entry)),
  );
}

function positiveInteger(value, fallback) {
  const parsed = Number(value);
  return Number.isInteger(parsed) && parsed > 0 ? parsed : fallback;
}

if (import.meta.url === `file://${process.argv[1]}`) {
  const port = positiveInteger(process.env.PORT, 8080);
  const server = createVelocityProxy();
  server.listen(port, '0.0.0.0', () => {
    console.info({ message: 'Velocity gateway listening', port });
  });
}
