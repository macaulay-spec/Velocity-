# VELOCITY Gateway

A zero-dependency Node 22 backend-for-frontend that keeps the upstream ZST credential out of the Android release binary.

## Protected routes

The gateway exposes only the routes used by VELOCITY:

- `GET /api/search`
- `GET /api/trending`
- `GET /api/hot-movies-series`
- `GET /api/item-details`
- `GET /api/media`
- `GET /api/v1/moviebox/movies`

Everything else—including registration and arbitrary proxy paths—is rejected.

## Security behavior

- Adds `x-api-key` only on server-to-ZST requests.
- Removes client `apikey` query parameters and incoming upstream credentials.
- Never follows upstream redirects with the credential.
- Validates IDs, pagination, title length, season, and episode.
- Removes numeric `subjectType` from resolver-compatible searches.
- Refuses content proxying in production until `CONTENT_RIGHTS_CONFIRMED=true` is explicitly configured.
- Supports bearer authorization, territory allowlisting, rate limiting, response-size limits, CORS allowlisting, and timeouts.
- Does not log query strings, search titles, API keys, media URLs, or response bodies.
- Marks resolver responses `private, no-store`.

## Run

```bash
cp .env.example .env
# Put a newly rotated server-only key in .env.
set -a && . ./.env && set +a
npm test
npm start
```

Readiness endpoints:

- `/health` checks the process.
- `/ready` checks that the key is configured and the upstream Trending route accepts it.

## Full API contract smoke test

The smoke test covers every route integrated by the Android client while printing only counts:

```bash
ZST_API_KEY='rotated-server-key' npm run smoke
INCLUDE_MEDIA_RESOLVER=true ZST_API_KEY='rotated-server-key' npm run smoke
```

The resolver check is opt-in because it creates signed playback URLs. The script validates their shape but never prints or stores them.

## Container

```bash
docker build -t velocity-gateway ./backend
docker run --rm -p 8080:8080 \
  -e ZST_API_KEY='rotated-server-key' \
  -e CONTENT_RIGHTS_CONFIRMED='true' \
  -e ALLOWED_TERRITORIES='NG,GB' \
  velocity-gateway
```

Terminate TLS at a trusted edge or load balancer. Production Android builds must set `VELOCITY_API_BASE_URL` to the resulting HTTPS origin. Set `TRUST_PROXY=true` only when that edge overwrites `X-Forwarded-For`.

`X-Velocity-Territory` is only a policy input and is not trustworthy when accepted directly from the public internet. In production, overwrite it at a trusted CDN/edge using verified geolocation or entitlement data.
